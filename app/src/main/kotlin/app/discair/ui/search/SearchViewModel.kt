package app.discair.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.discair.data.LibraryRepository
import app.discair.model.SearchEvent
import app.discair.model.SearchResult
import app.discair.net.ConnectionException
import app.discair.net.classifyException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds global search state across navigation and configuration changes, batches streamed SSE
 * results to avoid per-item list copies and recompositions, and caches recent completed queries.
 */
class SearchViewModel(
    private val repo: LibraryRepository,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val debounceMs: Long = 400L,
    private val batchWindowMs: Long = 60L,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
) : ViewModel() {
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private var job: Job? = null
    private var activeQuery: String = ""
    private val cache = object : LinkedHashMap<String, SearchState>(MAX_CACHE_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SearchState>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    fun onQueryChange(raw: String) = start(raw, immediate = false)

    fun submitNow(raw: String) = start(raw, immediate = true)

    private fun start(raw: String, immediate: Boolean) {
        val query = raw.trim().take(200)
        if (query.isEmpty()) {
            job?.cancel()
            job = null
            activeQuery = ""
            _state.value = SearchState()
            return
        }
        val scope = if (query.length < 2) "owned" else "all"
        val cacheKey = "$scope:$query"
        if (query == activeQuery && !immediate && (job?.isActive == true || _state.value.done)) {
            return
        }
        cache[cacheKey]?.let { cached ->
            job?.cancel()
            job = null
            activeQuery = query
            _state.value = cached
            return
        }
        if (query == activeQuery && immediate && job?.isActive == true && _state.value.running) {
            // Already actively streaming for this query.
            return
        }

        job?.cancel()
        activeQuery = query
        job = viewModelScope.launch {
            if (!immediate && debounceMs > 0L) {
                delay(debounceMs)
            }
            val initial = SearchState(running = true)
            _state.value = initial
            val collected = ArrayList<SearchResult>()
            var current = initial
            var lastFlushMs = clockMs()
            var sawOwned = false
            var sawUnowned = false
            var sawTerminal = false
            var dirty = false

            try {
                withContext(io) {
                    val context = currentCoroutineContext()
                    repo.search(query, scope) { event ->
                        context.ensureActive()
                        when (event) {
                            is SearchEvent.Capabilities -> {
                                if (!event.ownedIndexAvailable) {
                                    val notice = if (event.ownedIndexState == "building") {
                                        "Library index is building…"
                                    } else {
                                        "Library index is unavailable."
                                    }
                                    current = current.copy(indexNotice = notice)
                                    _state.value = current
                                }
                            }
                            is SearchEvent.Result -> {
                                collected += event.result
                                val firstInBucket = if (event.result.owned) {
                                    !sawOwned.also { sawOwned = true }
                                } else {
                                    !sawUnowned.also { sawUnowned = true }
                                }
                                val now = clockMs()
                                if (firstInBucket || batchWindowMs <= 0L || now - lastFlushMs >= batchWindowMs) {
                                    lastFlushMs = now
                                    dirty = false
                                    current = current.copy(results = collected.toList())
                                    _state.value = current
                                } else {
                                    dirty = true
                                }
                            }
                            is SearchEvent.Source -> {
                                if (event.source.state in PROBLEM_STATES && !current.sourceProblem) {
                                    current = current.copy(sourceProblem = true)
                                    _state.value = current
                                }
                            }
                            is SearchEvent.Done -> {
                                sawTerminal = true
                                dirty = false
                                current = current.copy(
                                    results = collected.toList(),
                                    running = false,
                                    done = true,
                                    partial = event.partial,
                                )
                                _state.value = current
                            }
                            is SearchEvent.Error -> {
                                sawTerminal = true
                                dirty = false
                                current = current.copy(
                                    results = collected.toList(),
                                    running = false,
                                    error = event.message,
                                )
                                _state.value = current
                            }
                        }
                    }
                }
                if (!sawTerminal) {
                    current = if (collected.isEmpty() && current.error == null) {
                        current.copy(running = false, error = "Search ended before completing.")
                    } else {
                        current.copy(
                            results = if (dirty) collected.toList() else current.results,
                            running = false,
                            done = true,
                            partial = true,
                        )
                    }
                    _state.value = current
                }
                if (current.done && !current.partial && !current.sourceProblem && current.error == null && current.indexNotice == null) {
                    cache[cacheKey] = current
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failure = (e as? ConnectionException)?.failure ?: classifyException(e, networkAvailable = true)
                _state.value = current.copy(
                    results = if (dirty) collected.toList() else current.results,
                    running = false,
                    error = failure.message,
                )
            }
        }
    }

    companion object {
        private const val MAX_CACHE_ENTRIES = 20
        private val PROBLEM_STATES = setOf("failed", "timeout", "rate_limited")
    }
}

class SearchViewModelFactory(private val repo: LibraryRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = SearchViewModel(repo) as T
}
