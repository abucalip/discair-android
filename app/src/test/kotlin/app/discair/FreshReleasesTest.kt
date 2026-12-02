package app.discair

import app.discair.data.CacheMiss
import app.discair.data.LibrarianRepository
import app.discair.data.ReadMode
import app.discair.model.FreshReleaseState
import app.discair.model.FreshReleaseType
import app.discair.model.FreshReleaseView
import app.discair.net.LibrarianClient
import app.discair.ui.discover.albumRoute
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class FreshReleasesTest {
    private val requests = mutableListOf<Request>()
    private var body = ""
    private val repo = LibrarianRepository(LibrarianClient(
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests += request
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("fixture")
                .body(body.toResponseBody()).build()
        }.build(), "https://fixture.test", "u", "p",
    ), "https://fixture.test")

    @Test fun filtersAreSentToServerAndReleaseOrderAndPrecisionArePreserved() {
        body = """{"state":"ready","items":[
            {"release_group_mbid":"future-id","artist":"The Artist","album":"Title","release_date":"2027-03",
             "primary_type":"EP","upcoming":true,"owned":false,"album_id":null,"label":"Upcoming","acquisition_available":false},
            {"release_group_mbid":"owned-id","artist":"The Artist","album":"Title","release_date":"2026-11-03",
             "primary_type":"Album","upcoming":false,"owned":true,"album_id":"navidrome-id","label":"Owned","acquisition_available":false},
            {"release_group_mbid":"unknown-id","artist":"The Artist","album":"Single","release_date":"2026",
             "primary_type":"Single","upcoming":false,"owned":null,"album_id":null,"label":"Out now","acquisition_available":false}
        ]}"""
        val releases = repo.freshReleases(FreshReleaseView.Personal, FreshReleaseType.All)
        val personal = requests.single()
        assertEquals("GET", personal.method)
        assertEquals("/api/discovery/fresh-releases", personal.url.encodedPath)
        assertEquals("personal", personal.url.queryParameter("view"))
        assertNull(personal.url.queryParameter("release_type"))
        assertEquals(listOf("2027-03", "2026-11-03", "2026"), releases.items.map { it.releaseDate })

        val (future, owned, unknown) = releases.items
        assertTrue(future.albumRoute().browseOnly)
        assertFalse(future.copy(acquisitionAvailable = true, upcoming = false).albumRoute().browseOnly)
        assertTrue(future.copy(owned = true, albumId = "local").albumRoute().browseOnly)
        assertEquals("navidrome-id", owned.albumRoute().id)
        assertFalse(owned.albumRoute().browseOnly)
        assertNull(unknown.owned)
        assertTrue(unknown.albumRoute().browseOnly)

        for (type in listOf(FreshReleaseType.Album, FreshReleaseType.EP, FreshReleaseType.Single)) {
            repo.freshReleases(FreshReleaseView.Upcoming, type)
            assertEquals("upcoming", requests.last().url.queryParameter("view"))
            assertEquals(type.parameter, requests.last().url.queryParameter("release_type"))
        }

        val route = future.albumRoute()
        assertNotEquals(owned.albumRoute().key, route.key)
        body = "event: section\ndata: {\"section\":\"album\"}\n\n"
        repo.albumPageStream(route.key, route.id, route.artist, route.name, route.year, route.mbid) {}
        assertEquals("future-id", requests.last().url.pathSegments.last())
        assertEquals("future-id", requests.last().url.queryParameter("mbid"))
        assertNull(requests.last().url.queryParameter("id"))

        val library = owned.albumRoute()
        repo.albumPageStream(library.key, library.id, library.artist, library.name, library.year, library.mbid) {}
        assertEquals("navidrome-id", requests.last().url.queryParameter("id"))
    }

    @Test fun unavailableAndUnconfiguredResponsesStayDistinctAndFreshReadsBypassOfflineCache() {
        for (state in listOf(FreshReleaseState.Unavailable, FreshReleaseState.Unconfigured, FreshReleaseState.Empty)) {
            body = """{"state":"${state.name.lowercase()}","items":[]}"""
            assertEquals(state, repo.freshReleases(FreshReleaseView.Personal, FreshReleaseType.All).state)
        }
        assertEquals(3, requests.size)
        assertThrows(CacheMiss::class.java) {
            ReadMode.only(true) { repo.freshReleases(FreshReleaseView.Personal, FreshReleaseType.All) }
        }
        assertEquals(3, requests.size)
    }
}
