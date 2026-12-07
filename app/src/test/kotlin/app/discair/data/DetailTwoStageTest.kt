package app.discair.data

import app.discair.model.AlbumPage
import app.discair.model.ArtistPage
import app.discair.net.LibrarianClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailTwoStageTest {
    private val origin = "https://librarian.example"

    private fun repo(reply: (Request) -> Triple<Int, String, String>): LibrarianRepository {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val (code, contentType, body) = reply(request)
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("fixture")
                .header("Content-Type", contentType)
                .body(body.toResponseBody(contentType.toMediaType()))
                .build()
        }.build()
        return LibrarianRepository(LibrarianClient(http, origin, "owner", "fixture"), origin)
    }

    @Test
    fun `albumPageStream emits fast local tracks before async enrichment`() {
        val enrichFlags = mutableListOf<String?>()
        val emissions = mutableListOf<AlbumPage>()
        val repository = repo { request ->
            enrichFlags += request.url.queryParameter("enrich")
            when (request.url.queryParameter("enrich")) {
                "false" -> Triple(
                    200,
                    "application/json",
                    """{"sections":{"album":{"available":true,"album":{"name":"Kind of Blue","artist":"Miles Davis","owned":true,"id":"al-1"}},"tracks":{"available":true,"items":[{"track_number":1,"title":"So What","owned":true,"navidrome_id":"nd-1","duration":562}]}}}""",
                )
                "true" -> Triple(
                    200,
                    "text/event-stream",
                    "event: section\ndata: {\"section\":\"description\",\"available\":true,\"description\":{\"paragraphs\":[\"Classic modal jazz.\"]}}\n\n" +
                        "event: done\ndata: {\"partial\":false}\n\n",
                )
                else -> Triple(404, "application/json", """{"error":"unexpected"}""")
            }
        }

        repository.albumPageStream("miles-davis/kind-of-blue", "al-1", "Miles Davis", "Kind of Blue", 1959) {
            emissions += it
        }

        assertEquals(listOf("false", "true"), enrichFlags)
        assertEquals(2, emissions.size)
        // First emission is the fast local response with playback-ready track.
        assertEquals("nd-1", emissions[0].sections.tracks.items.single().navidromeId)
        assertTrue(emissions[0].sections.description.description == null)
        // Second emission merges async enrichment while keeping local tracks.
        assertEquals("nd-1", emissions[1].sections.tracks.items.single().navidromeId)
        assertEquals(listOf("Classic modal jazz."), emissions[1].sections.description.description?.paragraphs)
    }

    @Test
    fun `artistPageStream emits fast local owned_tracks and preserves them through enrichment`() {
        val enrichFlags = mutableListOf<String?>()
        val emissions = mutableListOf<ArtistPage>()
        val repository = repo { request ->
            enrichFlags += request.url.queryParameter("enrich")
            when (request.url.queryParameter("enrich")) {
                "false" -> Triple(
                    200,
                    "application/json",
                    """{"sections":{"artist":{"available":true,"artist":{"name":"Miles Davis","owned":true,"id":"ar-1"}},"owned_tracks":{"available":true,"items":[{"navidrome_id":"nd-1","title":"So What","album":"Kind of Blue","album_id":"al-1","duration":562}]}}}""",
                )
                "true" -> Triple(
                    200,
                    "text/event-stream",
                    "event: section\ndata: {\"section\":\"bio\",\"available\":true,\"bio\":{\"text\":\"Trumpeter and composer.\"}}\n\n" +
                        "event: done\ndata: {\"partial\":false}\n\n",
                )
                else -> Triple(404, "application/json", """{"error":"unexpected"}""")
            }
        }

        repository.artistPageStream("miles-davis", "ar-1", "Miles Davis", null) {
            emissions += it
        }

        assertEquals(listOf("false", "true"), enrichFlags)
        assertEquals(2, emissions.size)
        assertEquals(listOf("nd-1"), emissions[0].sections.ownedTracks.items.map { it.navidromeId })
        assertEquals(listOf("nd-1"), emissions[1].sections.ownedTracks.items.map { it.navidromeId })
        assertEquals("Trumpeter and composer.", emissions[1].sections.bio.bio?.text)
    }

    @Test
    fun `artistPageStream falls through to enrichment when local returns 404 for unowned artist`() {
        val enrichFlags = mutableListOf<String?>()
        val emissions = mutableListOf<ArtistPage>()
        val repository = repo { request ->
            enrichFlags += request.url.queryParameter("enrich")
            when (request.url.queryParameter("enrich")) {
                "false" -> Triple(404, "application/json", """{"error":"not found"}""")
                "true" -> Triple(
                    200,
                    "text/event-stream",
                    "event: section\ndata: {\"section\":\"artist\",\"available\":true,\"artist\":{\"name\":\"Unowned Artist\",\"owned\":false}}\n\n" +
                        "event: done\ndata: {\"partial\":false}\n\n",
                )
                else -> Triple(500, "application/json", """{"error":"unexpected"}""")
            }
        }

        repository.artistPageStream("unowned-artist", null, "Unowned Artist", null) {
            emissions += it
        }

        assertEquals(listOf("false", "true"), enrichFlags)
        assertEquals(1, emissions.size)
        assertEquals("Unowned Artist", emissions[0].sections.artist.artist?.name)
    }
}
