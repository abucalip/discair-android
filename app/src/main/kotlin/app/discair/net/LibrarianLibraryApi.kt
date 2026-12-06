package app.discair.net

import app.discair.model.AlbumPage
import app.discair.model.ArtistPage
import app.discair.model.CreateLibraryPlaylist
import app.discair.model.GenreTiles
import app.discair.model.LibraryAlbum
import app.discair.model.LibraryArtist
import app.discair.model.LibraryPlaylistDetail
import app.discair.model.LibraryPlaylists
import app.discair.model.LibrarySong
import app.discair.model.Page
import app.discair.model.UpdateLibraryPlaylist
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/** Browse, detail and playlist calls over the authenticated Librarian session. */
interface LibrarianLibraryApi {
    @GET("api/library/artists")
    suspend fun artists(
        @Query("q") query: String? = null,
        @Query("sort") sort: String? = null,
        @Query("order") order: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Page<LibraryArtist>

    @GET("api/library/albums")
    suspend fun albums(
        @Query("q") query: String? = null,
        @Query("sort") sort: String? = null,
        @Query("order") order: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("filter") filter: String? = null,
    ): Page<LibraryAlbum>

    @GET("api/library/songs")
    suspend fun songs(
        @Query("q") query: String? = null,
        @Query("sort") sort: String? = null,
        @Query("order") order: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Page<LibrarySong>

    @GET("api/library/genres")
    suspend fun genres(): GenreTiles

    @Streaming
    @retrofit2.SkipCallbackExecutor
    @retrofit2.http.Headers("Accept: text/event-stream")
    @GET("api/search")
    fun search(
        @Query("q") query: String,
        @Query("types") types: String? = null,
        @Query("scope") scope: String? = null,
        @Query("limit") limit: Int? = null,
    ): retrofit2.Call<ResponseBody>

    @GET("api/artists/{key}")
    suspend fun artist(
        @Path("key") key: String,
        @Query("id") id: String? = null,
        @Query("enrich") enrich: Boolean = false,
        @Query("name") name: String? = null,
        @Query("mbid") mbid: String? = null,
        @Query("lang") language: String? = null,
    ): ArtistPage

    @GET("api/albums/{artist_key}/{album_key}")
    suspend fun album(
        @Path("artist_key") artistKey: String,
        @Path("album_key") albumKey: String,
        @Query("id") id: String? = null,
        @Query("enrich") enrich: Boolean = false,
        @Query("artist") artist: String? = null,
        @Query("name") name: String? = null,
        @Query("year") year: Int? = null,
        @Query("mbid") mbid: String? = null,
    ): AlbumPage

    @Streaming
    @GET("api/owned/artwork/{id}")
    suspend fun artwork(
        @Path("id") id: String,
        @Query("size") size: Int? = null,
        @Header("If-None-Match") etag: String? = null,
    ): Response<ResponseBody>

    @GET("api/playlists")
    suspend fun playlists(): LibraryPlaylists

    @GET("api/playlists/{id}")
    suspend fun playlist(@Path("id") id: String): LibraryPlaylistDetail

    @POST("api/playlists")
    suspend fun createPlaylist(@Body body: CreateLibraryPlaylist): LibraryPlaylistDetail

    @PATCH("api/playlists/{id}")
    suspend fun updatePlaylist(
        @Path("id") id: String,
        @Body body: UpdateLibraryPlaylist,
    ): LibraryPlaylistDetail

    @DELETE("api/playlists/{id}")
    suspend fun deletePlaylist(@Path("id") id: String): Response<Unit>
}
