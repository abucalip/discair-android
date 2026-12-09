package app.discair.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.discair.data.AlbumSort
import app.discair.data.ArtistSort
import app.discair.data.LibraryRepository
import app.discair.model.LibraryAlbum
import app.discair.model.LibraryArtist
import app.discair.model.LibraryPlaylistItem
import app.discair.model.PlaylistSort
import app.discair.model.PlaylistSource
import app.discair.model.filterAndSortPlaylists
import app.discair.model.parseIsoEpochSec
import app.discair.model.toLibraryPlaylistItem
import app.discair.net.ConnectionFailure
import app.discair.net.classifyException
import app.discair.player.SongSource
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LibraryTab { Artists, Albums, Playlists }

data class LibraryState(
    val tab: LibraryTab = LibraryTab.Artists,
    val query: String = "",
    val artistSort: ArtistSort = ArtistSort.Name,
    val albumSort: AlbumSort = AlbumSort.Name,
    val playlistSort: PlaylistSort = PlaylistSort.Updated,
    val playlistFilter: PlaylistSource = PlaylistSource.All,
    /** Null means the server's own starting direction for the sort. */
    val descending: Boolean? = null,
    val artists: List<LibraryArtist> = emptyList(),
    val albums: List<LibraryAlbum> = emptyList(),
    val allPlaylists: List<LibraryPlaylistItem> = emptyList(),
    val playlists: List<LibraryPlaylistItem> = emptyList(),
    val playlistMessage: String? = null,
    val nextCursor: String? = null,
    val total: Int? = null,
    /** `fresh`, `stale`, `building` or `unavailable`, as the server reports its owned index. */
    val indexState: String = "",
    val loading: Boolean = true,
    val failure: ConnectionFailure? = null,
) {
    val effectiveDescending: Boolean
        get() = descending ?: when (tab) {
            LibraryTab.Artists -> artistSort.startsDescending
            LibraryTab.Albums -> albumSort.startsDescending
            LibraryTab.Playlists -> playlistSort.startsDescending
        }
}

/** Browses the owned library in the server's order. Sorting and filtering happen on the server for artists/albums. */
class LibraryViewModel(
    private val repo: LibraryRepository,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val searchDelayMs: Long = 300,
    private val songSource: SongSource? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()
    private var job: Job? = null

    init { reload() }

    fun selectTab(tab: LibraryTab) {
        if (tab == _state.value.tab) return
        _state.update { it.copy(tab = tab, descending = null) }
        reload()
    }

    fun search(text: String) {
        val previous = _state.value
        _state.update { s ->
            val updated = s.copy(query = text)
            if (s.tab == LibraryTab.Playlists) updated.withFilteredPlaylists() else updated
        }
        if (previous.tab != LibraryTab.Playlists) {
            if (text.trim() == previous.query.trim()) return
            reload(debounce = text.isNotBlank())
        }
    }

    fun sortArtists(sort: ArtistSort) { _state.update { it.copy(artistSort = sort, descending = null) }; reload() }
    fun sortAlbums(sort: AlbumSort) { _state.update { it.copy(albumSort = sort, descending = null) }; reload() }
    fun sortPlaylists(sort: PlaylistSort) {
        _state.update { it.copy(playlistSort = sort, descending = null).withFilteredPlaylists() }
    }

    fun selectPlaylistFilter(filter: PlaylistSource) {
        _state.update { it.copy(playlistFilter = filter).withFilteredPlaylists() }
    }

    fun flipDirection() {
        _state.update { s ->
            val updated = s.copy(descending = !s.effectiveDescending)
            if (s.tab == LibraryTab.Playlists) updated.withFilteredPlaylists() else updated
        }
        if (_state.value.tab != LibraryTab.Playlists) reload()
    }

    fun retry() = reload()

    fun clearPlaylistMessage() { _state.update { it.copy(playlistMessage = null) } }

    fun createPlaylist(name: String, songIds: List<String> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val source = songSource ?: run {
            _state.update { it.copy(playlistMessage = "Navidrome is unavailable.") }
            return
        }
        viewModelScope.launch {
            try {
                withContext(io) { source.createPlaylist(trimmed, songIds) }
                _state.update { it.copy(playlistMessage = "Created playlist \"$trimmed\".") }
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(playlistMessage = e.message ?: "Couldn't create playlist.") }
            }
        }
    }

    fun renamePlaylist(item: LibraryPlaylistItem, newName: String) {
        val trimmed = newName.trim()
        val id = item.navidromeId ?: return
        if (trimmed.isEmpty()) return
        val source = songSource ?: return
        viewModelScope.launch {
            try {
                withContext(io) { source.updatePlaylist(id, name = trimmed) }
                _state.update { it.copy(playlistMessage = "Renamed to \"$trimmed\".") }
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(playlistMessage = e.message ?: "Couldn't rename playlist.") }
            }
        }
    }

    fun togglePlaylistPublic(item: LibraryPlaylistItem) {
        val id = item.navidromeId ?: return
        val source = songSource ?: return
        val nextPublic = !item.isPublic
        viewModelScope.launch {
            try {
                withContext(io) { source.updatePlaylist(id, isPublic = nextPublic) }
                _state.update { it.copy(playlistMessage = if (nextPublic) "Playlist is now public." else "Playlist is now private.") }
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(playlistMessage = e.message ?: "Couldn't update visibility.") }
            }
        }
    }

    fun duplicatePlaylist(item: LibraryPlaylistItem) {
        val source = songSource ?: return
        viewModelScope.launch {
            try {
                val songIds = withContext(io) {
                    when {
                        item.navidromeId != null -> source.playlistSongs(item.navidromeId).map { it.id }
                        item.previewId != null -> repo.radioMix(item.previewId).playbackItems().map { it.songId }
                        item.editionId != null -> repo.inboxEdition(item.editionId).playbackItems().map { it.songId }
                        else -> emptyList()
                    }
                }
                val copyName = "${item.title} (Copy)"
                withContext(io) { source.createPlaylist(copyName, songIds) }
                _state.update { it.copy(playlistMessage = "Duplicated as \"$copyName\".") }
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(playlistMessage = e.message ?: "Couldn't duplicate playlist.") }
            }
        }
    }

    fun deletePlaylist(item: LibraryPlaylistItem) {
        viewModelScope.launch {
            try {
                withContext(io) {
                    when {
                        item.source == PlaylistSource.RadioMix && item.previewId != null -> repo.unpinRadioMix(item.previewId)
                        item.navidromeId != null -> songSource?.deletePlaylist(item.navidromeId)
                    }
                }
                _state.update { s ->
                    s.copy(
                        allPlaylists = s.allPlaylists.filterNot { it.id == item.id },
                        playlistMessage = "Removed \"${item.title}\".",
                    ).withFilteredPlaylists()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(playlistMessage = e.message ?: "Couldn't delete playlist.") }
            }
        }
    }

    fun exportRadioMix(item: LibraryPlaylistItem) {
        val previewId = item.previewId ?: return
        viewModelScope.launch {
            try {
                val res = withContext(io) { repo.exportRadioMix(previewId) }
                _state.update { it.copy(playlistMessage = "Exported ${res.savedCount} tracks to Navidrome.") }
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(playlistMessage = e.message ?: "Couldn't export mix.") }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.nextCursor == null || s.tab == LibraryTab.Playlists) return
        job = viewModelScope.launch { fetch(s, s.nextCursor, append = true) }
    }

    private fun reload(debounce: Boolean = false) {
        job?.cancel()
        if (!debounce) {
            _state.update { it.copy(loading = true, failure = null, nextCursor = null) }
        }
        job = viewModelScope.launch {
            if (debounce && searchDelayMs > 0L) delay(searchDelayMs)
            _state.update { it.copy(loading = true, failure = null, nextCursor = null) }
            fetch(_state.value, null, append = false)
        }
    }

    private suspend fun fetch(s: LibraryState, cursor: String?, append: Boolean) {
        _state.update { it.copy(loading = true, failure = null) }
        try {
            when (s.tab) {
                LibraryTab.Artists -> {
                    val page = withContext(io) { repo.artists(s.query, s.artistSort, s.descending, cursor) }
                    _state.update {
                        it.copy(
                            artists = if (append) it.artists + page.items else page.items,
                            nextCursor = page.nextCursor, total = page.total,
                            indexState = page.indexState, loading = false,
                        )
                    }
                }
                LibraryTab.Albums -> {
                    val page = withContext(io) { repo.albums(s.query, s.albumSort, s.descending, cursor) }
                    _state.update {
                        it.copy(
                            albums = if (append) it.albums + page.items else page.items,
                            nextCursor = page.nextCursor, total = page.total,
                            indexState = page.indexState, loading = false,
                        )
                    }
                }
                LibraryTab.Playlists -> {
                    val playlists = withContext(io) {
                        val combined = mutableListOf<LibraryPlaylistItem>()
                        var firstFailure: Exception? = null
                        var anySuccess = false

                        if (songSource != null) {
                            try {
                                songSource.playlists().forEach { p ->
                                    combined += LibraryPlaylistItem(
                                        id = "nd:${p.id}",
                                        title = p.name,
                                        source = if (p.isSmart) PlaylistSource.Smart else PlaylistSource.Navidrome,
                                        trackCount = p.songCount,
                                        durationSec = p.durationSec,
                                        updatedAtEpochSec = parseIsoEpochSec(p.changed),
                                        isPublic = p.isPublic,
                                        coverArtId = p.coverArt,
                                        navidromeId = p.id,
                                    )
                                }
                                anySuccess = true
                            } catch (e: CancellationException) { throw e }
                            catch (e: Exception) { if (firstFailure == null) firstFailure = e }
                        }

                        try {
                            repo.savedRadioMixes().items.forEach { combined += it.toLibraryPlaylistItem() }
                            anySuccess = true
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { if (firstFailure == null) firstFailure = e }

                        try {
                            repo.playlistInbox().items.forEach { combined += it.toLibraryPlaylistItem() }
                            anySuccess = true
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { if (firstFailure == null) firstFailure = e }

                        if (!anySuccess && firstFailure != null) throw firstFailure
                        combined
                    }
                    _state.update {
                        it.copy(allPlaylists = playlists, loading = false, nextCursor = null).withFilteredPlaylists()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            kotlin.coroutines.coroutineContext.ensureActive()
            _state.update { it.copy(loading = false, failure = classifyException(e, networkAvailable = true)) }
        }
    }

    private fun LibraryState.withFilteredPlaylists(): LibraryState {
        val visible = filterAndSortPlaylists(allPlaylists, query, playlistFilter, playlistSort, effectiveDescending)
        return copy(playlists = visible, total = visible.size)
    }
}

class LibraryViewModelFactory(
    private val repo: LibraryRepository,
    private val songSource: SongSource? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        LibraryViewModel(repo, songSource = songSource) as T
}
