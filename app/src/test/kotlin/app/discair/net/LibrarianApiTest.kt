package app.discair.net

import app.discair.model.CreateLibraryPlaylist
import app.discair.model.UpdateLibraryPlaylist
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarianApiTest {
    private fun api(reply: (Request) -> Pair<Int, String>): LibrarianLibraryApi {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val (code, body) = reply(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(code).message("fixture").body(body.toResponseBody()).build()
        }.build()
        return LibrarianClient(http, "https://librarian.example", "owner", "fixture").libraryApi
    }

    @Test
    fun `browse uses server cursors snapshots and playback fields`() = runTest {
        val api = api { request ->
            when (request.url.encodedPath) {
                "/api/library/artists" -> 200 to """{"items":[{"id":"nd-artist","key":"canonical"}]}"""
                "/api/library/albums" -> {
                    assertEquals("recent", request.url.queryParameter("filter"))
                    200 to """{"items":[{"key":"record","artist_key":"canonical"}]}"""
                }
                "/api/library/songs" -> {
                    assertEquals("A & B", request.url.queryParameter("q"))
                    assertEquals("opaque+cursor", request.url.queryParameter("cursor"))
                    assertEquals("desc", request.url.queryParameter("order"))
                    assertEquals("20", request.url.queryParameter("limit"))
                    200 to """{"items":[$track],"snapshot_at":"2026-12-06T10:00:00Z",
                        "next_cursor":"next","total":2,"index_state":"ready"}"""
                }
                "/api/library/genres" -> 200 to """{"items":[
                    {"name":"Drum & Bass","tag":"drum & bass","album_count":4,"song_count":21}]}"""
                else -> error("Unexpected request ${request.url}")
            }
        }

        assertEquals("canonical", api.artists().items.single().key)
        assertEquals("canonical", api.albums(filter = "recent").items.single().artistKey)
        val page = api.songs(query = "A & B", cursor = "opaque+cursor", limit = 20, order = "desc")
        assertEquals("2026-12-06T10:00:00Z", page.snapshotAt)
        assertEquals("next", page.nextCursor)
        assertEquals("nd-track", page.items.single().navidromeId)
        assertEquals(2, page.items.single().discNumber)
        assertNull(page.items.single().bitDepth)
        assertEquals(21, api.genres().items.single().songCount)
    }

    @Test
    fun `detail defaults to local data and search stays streaming`() = runTest {
        val api = api { request ->
            when (request.url.encodedPath) {
                "/api/artists/a%2Fb" -> {
                    assertEquals("false", request.url.queryParameter("enrich"))
                    200 to """{"sections":{"owned_tracks":{"available":true,"items":[
                        {"navidrome_id":"nd-track","title":"Track","disc_number":2}]}}}"""
                }
                "/api/albums/a/album" -> {
                    assertEquals("true", request.url.queryParameter("enrich"))
                    assertEquals("nd-album", request.url.queryParameter("id"))
                    200 to """{"sections":{"tracks":{"items":[$track]}}}"""
                }
                "/api/search" -> {
                    assertEquals("owned", request.url.queryParameter("scope"))
                    200 to "event: done\ndata: {}\n\n"
                }
                "/api/owned/artwork/cover" -> {
                    assertEquals("\"cover\"", request.header("If-None-Match"))
                    304 to ""
                }
                else -> error("Unexpected request ${request.url}")
            }
        }

        assertEquals("nd-track", api.artist("a/b").sections.ownedTracks.items.single().navidromeId)
        assertEquals("nd-track", api.album("a", "album", id = "nd-album", enrich = true)
            .sections.tracks.items.single().navidromeId)
        assertTrue(api.search("artist", scope = "owned").use { it.string() }.startsWith("event: done"))
        assertEquals(304, api.artwork("cover", etag = "\"cover\"").code())
    }

    @Test
    fun `playlist writes preserve duplicates and distinguish omitted and empty tracks`() = runTest {
        val bodies = mutableListOf<String>()
        val api = api { request ->
            request.body?.let { body -> bodies += Buffer().also(body::writeTo).readUtf8() }
            when (request.method) {
                "GET" -> if (request.url.encodedPath == "/api/playlists") {
                    200 to """{"items":[$summary]}"""
                } else {
                    assertEquals("/api/playlists/p%2F1", request.url.encodedPath)
                    200 to detail
                }
                "POST" -> 201 to detail
                "PATCH" -> 200 to detail
                "DELETE" -> 204 to ""
                else -> error("Unexpected request ${request.method}")
            }
        }

        assertNull(api.playlists().items.single().tracks)
        assertEquals(listOf("nd-track", "nd-track"), api.playlist("p/1").tracks?.map { it.navidromeId })
        assertEquals(20.5, api.createPlaylist(CreateLibraryPlaylist("New", listOf("a", "a"))).duration)
        api.updatePlaylist("p/1", UpdateLibraryPlaylist(name = "Renamed"))
        api.updatePlaylist("p/1", UpdateLibraryPlaylist(trackIds = emptyList()))
        assertEquals(204, api.deletePlaylist("p/1").code())
        assertEquals(listOf(
            """{"name":"New","track_ids":["a","a"]}""",
            """{"name":"Renamed"}""",
            """{"track_ids":[]}""",
        ), bodies)
    }

    @Test
    fun `unauthorized reads re-login once and forbidden writes surface the error`() = runTest {
        var reads = 0
        var logins = 0
        val api = api { request ->
            when (request.url.encodedPath) {
                "/api/library/genres" -> if (++reads == 1) 401 to "{}" else 200 to """{"items":[]}"""
                "/api/auth/login" -> {
                    logins++
                    200 to "{}"
                }
                else -> 403 to """{"detail":"Only the playlist owner can edit or delete it."}"""
            }
        }

        assertTrue(api.genres().items.isEmpty())
        val error = runCatching { api.deletePlaylist("forbidden") }.exceptionOrNull()
        assertEquals(ConnectionFailure.Unauthorised("Only the playlist owner can edit or delete it."),
            (error as ConnectionException).failure)
        assertEquals(2, reads)
        assertEquals(1, logins)
    }

    private companion object {
        const val track = """{"id":"nd-track","navidrome_id":"nd-track","title":"Track",
            "duration":34,"bit_rate":320,"sampling_rate":44100,"bit_depth":null,"suffix":"mp3",
            "track_number":3,"disc_number":2,"artwork_url":"/api/owned/artwork/cover"}"""
        const val summary = """{"id":"p/1","name":"Playlist","owner":"owner","comment":"",
            "public":false,"duration":20.5,"changed":null,"track_count":2}"""
        val detail = summary.dropLast(1) + ""","tracks":[$track,$track]}"""
    }
}
