package app.discair

import app.discair.data.CacheMiss
import app.discair.data.LibrarianRepository
import app.discair.data.ReadMode
import app.discair.model.CoverColorResponse
import app.discair.model.CoverColorState
import app.discair.model.CoverColorSwatch
import app.discair.net.LibrarianClient
import app.discair.ui.discover.albumRoute
import app.discair.ui.discover.coverColorActionLabel
import app.discair.ui.discover.coverColorRowDescription
import app.discair.ui.discover.coverColorStatusText
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class CoverColorTest {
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

    @Test fun swatchesHaveUniqueSixDigitHexAndTalkBackLabels() {
        assertEquals(9, CoverColorSwatch.entries.size)
        assertEquals(CoverColorSwatch.entries.size, CoverColorSwatch.entries.map { it.hex }.toSet().size)
        for (swatch in CoverColorSwatch.entries) {
            assertTrue("Expected 6-digit lowercase hex for ${swatch.name}", swatch.hex.matches(Regex("[0-9a-f]{6}")))
            assertEquals("${swatch.label} cover color", swatch.talkBackLabel)
        }
    }

    @Test fun coverColorQueryPreservesSimilarityOrderAndAlbumNavigation() {
        body = """{"color":"3b82f6","state":"ready","index_state":"ready","total_count":3,"items":[
            {"release_mbid":"rel-1","artist":"Miles Davis","album":"Kind of Blue","rgb":[59,130,246],"distance":4.5,
             "cover_url":"https://coverartarchive.org/release/rel-1/front-250","owned":true,"album_id":"nav-1",
             "artist_key":"miles-davis","album_key":"kind-of-blue"},
            {"release_mbid":"rel-2","artist":"Joni Mitchell","album":"Blue","rgb":[60,128,240],"distance":9.0,
             "cover_url":null,"owned":false,"album_id":null,"artist_key":"joni-mitchell","album_key":"blue"},
            {"release_mbid":"rel-3","artist":"Weezer","album":"Blue Album","rgb":null,"distance":15.0,
             "cover_url":null,"owned":null,"album_id":null,"artist_key":"","album_key":""}
        ]}"""

        val response = repo.coverColor(CoverColorSwatch.Blue.hex)
        val request = requests.single()
        assertEquals("GET", request.method)
        assertEquals("/api/discovery/cover-color", request.url.encodedPath)
        assertEquals("3b82f6", request.url.queryParameter("color"))
        assertEquals("25", request.url.queryParameter("count"))
        assertEquals(CoverColorState.Ready, response.state)
        assertEquals(listOf("rel-1", "rel-2", "rel-3"), response.items.map { it.releaseMbid })

        val (owned, unowned, unknown) = response.items
        assertEquals("3 matching covers", coverColorStatusText(CoverColorSwatch.Blue, response))
        assertEquals("Reload results", coverColorActionLabel(response.state))
        assertEquals("Kind of Blue, Miles Davis, In your library", coverColorRowDescription(owned))
        assertEquals("Blue, Joni Mitchell, Outside your library", coverColorRowDescription(unowned))
        assertEquals("Blue Album, Weezer", coverColorRowDescription(unknown))

        val ownedRoute = owned.albumRoute()
        assertEquals("miles-davis/kind-of-blue", ownedRoute.key)
        assertEquals("nav-1", ownedRoute.id)
        assertFalse(ownedRoute.browseOnly)

        val unownedRoute = unowned.albumRoute()
        assertEquals("joni-mitchell/blue", unownedRoute.key)
        assertNull(unownedRoute.id)
        assertEquals("Joni Mitchell", unownedRoute.artist)
        assertEquals("Blue", unownedRoute.name)
        assertFalse(unownedRoute.browseOnly)

        val unknownRoute = unknown.albumRoute()
        assertTrue(unknownRoute.key.contains("/"))
        assertNull(unknownRoute.id)

        body = "event: section\ndata: {\"section\":\"album\"}\n\n"
        repo.albumPageStream(ownedRoute.key, ownedRoute.id, ownedRoute.artist, ownedRoute.name, ownedRoute.year, ownedRoute.mbid) {}
        assertEquals(listOf("api", "albums", "miles-davis", "kind-of-blue"), requests.last().url.pathSegments)
        assertEquals("nav-1", requests.last().url.queryParameter("id"))

        repo.albumPageStream(unownedRoute.key, unownedRoute.id, unownedRoute.artist, unownedRoute.name, unownedRoute.year, unownedRoute.mbid) {}
        assertEquals(listOf("api", "albums", "joni-mitchell", "blue"), requests.last().url.pathSegments)
        assertNull(requests.last().url.queryParameter("id"))
        assertEquals("Joni Mitchell", requests.last().url.queryParameter("artist"))
        assertEquals("Blue", requests.last().url.queryParameter("name"))
    }

    @Test fun unavailableUnconfiguredEmptyStatesAndOfflineBypassWork() {
        for (state in listOf(CoverColorState.Unavailable, CoverColorState.Unconfigured, CoverColorState.Empty)) {
            body = """{"color":"dc2626","state":"${state.name.lowercase()}","index_state":null,"total_count":0,"items":[]}"""
            val response = repo.coverColor(CoverColorSwatch.Red.hex)
            assertEquals(state, response.state)
            assertTrue(coverColorStatusText(CoverColorSwatch.Red, response).isNotBlank())
        }
        assertEquals("Try again", coverColorActionLabel(CoverColorState.Unavailable))
        assertEquals("Reload results", coverColorActionLabel(CoverColorState.Unconfigured))
        assertEquals("Reload results", coverColorActionLabel(CoverColorState.Empty))
        assertEquals("No covers matched red.", coverColorStatusText(CoverColorSwatch.Red, CoverColorResponse("dc2626", CoverColorState.Empty)))

        assertEquals(3, requests.size)
        assertThrows(CacheMiss::class.java) {
            ReadMode.only(true) { repo.coverColor(CoverColorSwatch.Red.hex) }
        }
        assertEquals(3, requests.size)
    }
}
