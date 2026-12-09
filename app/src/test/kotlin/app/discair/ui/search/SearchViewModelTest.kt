package app.discair.ui.search

import app.discair.data.AlbumSort
import app.discair.data.ArtistSort
import app.discair.data.LibraryRepository
import app.discair.data.Shelves
import app.discair.model.AlbumLinks
import app.discair.model.AlbumPage
import app.discair.model.ArtistPage
import app.discair.model.DiscoveryResult
import app.discair.model.FeedbackAction
import app.discair.model.GenrePage
import app.discair.model.GenreTiles
import app.discair.model.GetState
import app.discair.model.LibraryAlbum
import app.discair.model.LibraryArtist
import app.discair.model.Page
import app.discair.model.Picks
import app.discair.model.SearchEvent
import app.discair.model.SearchResult
import app.discair.model.Shelf
import app.discair.model.parseSearchEvent
import app.discair.ui.common.IndexListsRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val main = UnconfinedTestDispatcher()

    private class FakeSearchRepo : LibraryRepository {
        data class Call(val query: String, val scope: String)
        val calls = mutableListOf<Call>()
        var streamHandler: suspend (String, String, (SearchEvent) -> Unit) -> Unit = { _, _, _ -> }

        override fun absolute(path: String) = path
        override fun artists(query: String, sort: ArtistSort, descending: Boolean?, cursor: String?) = Page<LibraryArtist>()
        override fun albums(query: String, sort: AlbumSort, descending: Boolean?, cursor: String?) = Page<LibraryAlbum>()
        override fun picks(count: Int) = Picks()
        override fun genres() = GenreTiles()
        override fun shelf(shelf: Shelves, count: Int) = Shelf()
        override fun artistPage(key: String, id: String?, name: String?, mbid: String?) = ArtistPage()
        override fun albumPage(key: String, id: String?, artist: String?, name: String?, year: Int?) = AlbumPage()
        override fun genrePage(tag: String) = GenrePage()
        override fun discovery(list: String, count: Int) = DiscoveryResult(emptyList(), false, null)
        override fun feedback(action: FeedbackAction, artist: String, album: String, metadata: kotlinx.serialization.json.JsonObject) = Unit
        override fun refreshList(list: String) = Unit
        override fun artistBio(artist: String): String? = null
        override suspend fun search(query: String, onEvent: (SearchEvent) -> Unit) = search(query, "all", onEvent)
        override suspend fun search(query: String, scope: String, onEvent: (SearchEvent) -> Unit) {
            calls += Call(query, scope)
            streamHandler(query, scope, onEvent)
        }
        override fun albumLinks(artist: String, album: String, mbid: String?) = AlbumLinks()
        override fun albumImage(artist: String, album: String, rgid: String?): String? = null
        override fun artistImage(name: String): String? = null
        override fun acquireAlbum(artist: String, album: String, metadata: kotlinx.serialization.json.JsonObject) = GetState.Idle
        override fun acquireTrack(artist: String, album: String, title: String, trackNumber: Int?, year: Int?, metadata: kotlinx.serialization.json.JsonObject?) = GetState.Idle
        override fun acquisitions() = emptyList<app.discair.model.AcquisitionJob>()
        override fun acquisitionStream(onSnapshot: (List<app.discair.model.AcquisitionJob>) -> Unit, onProblem: (String) -> Unit) = Unit
        override fun skipSource(artist: String, album: String): String? = null
        override fun dismissAcquisition(artist: String, album: String): String? = null
    }

    @Before fun setUp() = Dispatchers.setMain(main)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun cachesCompletedNonPartialQueriesAndSkipsDuplicateNetworkCalls() {
        val repo = FakeSearchRepo()
        val hit = SearchResult(type = "artist", owned = true, id = "a1", key = "air", name = "Air")
        repo.streamHandler = { _, _, emit ->
            emit(SearchEvent.Capabilities(ownedIndexAvailable = true, ownedIndexState = "fresh"))
            emit(SearchEvent.Result(hit))
            emit(SearchEvent.Done(partial = false))
        }
        val vm = SearchViewModel(repo, io = main, debounceMs = 0L, batchWindowMs = 0L)
        vm.onQueryChange("air")
        assertEquals(1, repo.calls.size)
        assertEquals(listOf(hit), vm.state.value.results)

        vm.onQueryChange("")
        assertTrue(vm.state.value.results.isEmpty())

        vm.onQueryChange("air")
        assertEquals(1, repo.calls.size)
        assertEquals(listOf(hit), vm.state.value.results)
        assertTrue(vm.state.value.done)
    }

    @Test fun singleCharacterQueryUsesOwnedScopeAndTwoCharsUseAllScope() {
        val repo = FakeSearchRepo()
        repo.streamHandler = { _, _, emit -> emit(SearchEvent.Done(partial = false)) }
        val vm = SearchViewModel(repo, io = main, debounceMs = 0L, batchWindowMs = 0L)

        vm.onQueryChange("a")
        vm.onQueryChange("ai")

        assertEquals(listOf(FakeSearchRepo.Call("a", "owned"), FakeSearchRepo.Call("ai", "all")), repo.calls)
    }

    @Test fun submitNowBypassesDebounceDelay() {
        val scheduler = StandardTestDispatcher()
        Dispatchers.setMain(scheduler)
        val repo = FakeSearchRepo()
        repo.streamHandler = { _, _, emit -> emit(SearchEvent.Done(partial = false)) }
        val vm = SearchViewModel(repo, io = scheduler, debounceMs = 400L, batchWindowMs = 0L)

        vm.onQueryChange("radiohead")
        scheduler.scheduler.advanceTimeBy(100L)
        scheduler.scheduler.runCurrent()
        assertEquals(0, repo.calls.size)

        vm.submitNow("radiohead")
        scheduler.scheduler.runCurrent()
        assertEquals(1, repo.calls.size)
        assertTrue(vm.state.value.done)
    }

    @Test fun aNewQueryClearsThePreviousRowsBeforeDebounce() {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        val scheduler = dispatcher.scheduler
        val repo = FakeSearchRepo()
        val hit = SearchResult(type = "artist", owned = true, id = "a1", key = "air", name = "Air")
        repo.streamHandler = { _, _, emit ->
            emit(SearchEvent.Result(hit))
            emit(SearchEvent.Done(partial = false))
        }
        val vm = SearchViewModel(repo, io = dispatcher)
        vm.submitNow("air")
        scheduler.runCurrent()
        assertEquals(listOf(hit), vm.state.value.results)

        vm.onQueryChange("radiohead")
        assertEquals("radiohead", vm.state.value.query)
        assertTrue(vm.state.value.results.isEmpty())
        assertEquals("Searching…", vm.state.value.status)
        scheduler.advanceTimeBy(399)
        scheduler.runCurrent()
        assertEquals(1, repo.calls.size)
        vm.onQueryChange("")
        scheduler.runCurrent()
    }

    @Test fun bufferedResultsFlushWhileTheStreamIsIdle() {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        val scheduler = dispatcher.scheduler
        val repo = FakeSearchRepo()
        val first = SearchResult(type = "artist", owned = true, id = "a1", key = "air", name = "Air")
        val second = first.copy(type = "album", id = "b1", key = "air/moon safari", name = "Moon Safari")
        repo.streamHandler = { _, _, emit ->
            emit(SearchEvent.Result(first))
            emit(SearchEvent.Result(second))
            awaitCancellation()
        }
        val vm = SearchViewModel(repo, io = dispatcher)
        vm.submitNow("air")
        scheduler.runCurrent()
        assertEquals(listOf(first), vm.state.value.results)

        scheduler.advanceTimeBy(60)
        scheduler.runCurrent()
        assertEquals(listOf(first, second), vm.state.value.results)
        assertTrue(vm.state.value.running)
        vm.onQueryChange("")
        scheduler.runCurrent()
        assertTrue(vm.state.value.results.isEmpty())
    }

    @Test fun anEmptyPartialSearchReportsIncompleteResults() {
        val repo = FakeSearchRepo()
        repo.streamHandler = { _, _, emit -> emit(SearchEvent.Done(partial = true)) }
        val vm = SearchViewModel(repo, io = main, debounceMs = 0)
        vm.onQueryChange("radiohead")
        assertEquals("Some sources did not answer, so this may be incomplete.", vm.state.value.status)
    }

    @Test fun capabilitiesBuildingIndexSetsIndexNoticeAndDoesNotCache() {
        val repo = FakeSearchRepo()
        repo.streamHandler = { _, _, emit ->
            emit(SearchEvent.Capabilities(ownedIndexAvailable = false, ownedIndexState = "building"))
            emit(SearchEvent.Done(partial = true))
        }
        val vm = SearchViewModel(repo, io = main, debounceMs = 0L, batchWindowMs = 0L)

        vm.onQueryChange("air")
        assertEquals("Library index is building…", vm.state.value.indexNotice)
        assertTrue(vm.state.value.partial)

        vm.onQueryChange("")
        vm.onQueryChange("air")
        assertEquals(2, repo.calls.size)
    }

    @Test fun prematureEofReportsErrorWhenEmptyAndPartialWhenResultsArrived() {
        val repo = FakeSearchRepo()
        repo.streamHandler = { _, _, _ -> /* stream closes without done/error */ }
        val vm = SearchViewModel(repo, io = main, debounceMs = 0L, batchWindowMs = 0L)

        vm.onQueryChange("nothing")
        assertNotNull(vm.state.value.error)
        assertFalse(vm.state.value.done)

        val hit = SearchResult(type = "artist", owned = true, id = "a1", key = "air", name = "Air")
        repo.streamHandler = { _, _, emit -> emit(SearchEvent.Result(hit)) }
        vm.onQueryChange("air")
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.done)
        assertTrue(vm.state.value.partial)
        assertEquals(listOf(hit), vm.state.value.results)
    }

    @Test fun capabilitiesParserReadsOwnedIndexAvailabilityAndState() {
        val building = parseSearchEvent(
            "capabilities",
            """{"owned_index":{"available":false,"reason":"index_building","state":"building"}}""",
        ) as SearchEvent.Capabilities
        assertFalse(building.ownedIndexAvailable)
        assertEquals("building", building.ownedIndexState)
    }

    @Test fun searchKeyDisambiguatesBlankIdAlbumsByArtist() {
        val a = SearchResult(type = "album", owned = false, id = "", key = "", name = "Greatest Hits", artist = "Artist One")
        val b = SearchResult(type = "album", owned = false, id = "", key = "", name = "Greatest Hits", artist = "Artist Two")
        assertNotEquals(IndexListsRules.searchKey(a), IndexListsRules.searchKey(b))
    }
}
