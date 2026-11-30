package app.discair

import app.discair.data.LibrarianRepository
import app.discair.net.LibrarianClient
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtistPhotoRepositoryTest {
    @Test fun artistPhotoLookupPicksUpChangesFromAnotherClient() {
        var body = """{"artwork_url":null}"""
        val baseUrl = "https://fixture.test"
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("/api/artist-image", request.url.encodedPath)
            assertEquals("An Artist", request.url.queryParameter("name"))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200)
                .message("OK").body(body.toResponseBody()).build()
        }.build()
        val repo = LibrarianRepository(LibrarianClient(http, baseUrl, "u", "p"), baseUrl)

        assertNull(repo.artistImage("An Artist"))
        body = """{"artwork_url":"https://upload.wikimedia.org/photo.jpg","chosen":true}"""
        assertEquals("https://upload.wikimedia.org/photo.jpg", repo.artistImage("An Artist"))
        body = """{"artwork_url":"https://images.example.test/default.jpg"}"""
        assertEquals("https://images.example.test/default.jpg", repo.artistImage("An Artist"))
    }
}
