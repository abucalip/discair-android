package app.discair.player

import app.discair.model.CreateLibraryPlaylist
import app.discair.model.LibraryPlaylistDetail
import app.discair.model.UpdateLibraryPlaylist
import app.discair.net.ConnectionException
import app.discair.net.ConnectionFailure
import app.discair.net.LibrarianLibraryApi
import java.io.IOException
import kotlinx.coroutines.runBlocking
import retrofit2.HttpException

/** One song in the owner's library. Only songs in the owner's library can come from here. */
data class SongRef(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: String,
    val track: Int?,
    val disc: Int?,
    val durationSec: Int,
    val year: Int? = null,
    val bitRateKbps: Int? = null,
    val suffix: String = "",
    val bitDepth: Int? = null,
    val samplingRateHz: Int? = null,
)

enum class SongSourceProblem { Unreachable, Unauthorised, NotFound, Other }

class SongSourceException(val problem: SongSourceProblem, message: String) : Exception(message)

/** One playlist as Librarian lists it via `GET /api/playlists`. */
data class NavidromePlaylist(
    val id: String,
    val name: String,
    val songCount: Int,
    val durationSec: Int,
    val isPublic: Boolean = false,
    val changed: String? = null,
    val coverArt: String? = null,
    val isSmart: Boolean = false,
)

/** Where library song and playlist lists come from. Backed by Librarian's HTTP API. */
interface SongSource {
    /** The album's songs in play order. Throws [SongSourceException]. */
    fun albumSongs(albumId: String): List<SongRef>

    /** The ids of the artist's owned albums. Throws [SongSourceException]. */
    fun artistAlbumIds(artistId: String): List<String>

    /** Playlists from Librarian (`GET /api/playlists`). */
    fun playlists(): List<NavidromePlaylist> = emptyList()

    /** A playlist's songs in playlist order (`GET /api/playlists/{id}`). */
    fun playlistSongs(playlistId: String): List<SongRef> = emptyList()

    /** Creates a playlist via Librarian (`POST /api/playlists`). */
    fun createPlaylist(name: String, songIds: List<String> = emptyList()): NavidromePlaylist =
        throw UnsupportedOperationException()

    /** Updates playlist metadata via Librarian (`PATCH /api/playlists/{id}`). */
    fun updatePlaylist(playlistId: String, name: String? = null, isPublic: Boolean? = null): Unit =
        throw UnsupportedOperationException()

    /** Deletes a playlist via Librarian (`DELETE /api/playlists/{id}`). */
    fun deletePlaylist(playlistId: String): Unit = throw UnsupportedOperationException()
}

/** Reads album, artist, and playlist data from Librarian (`/api/albums`, `/api/artists`, `/api/playlists`). */
class LibrarianSongSource(
    private val api: LibrarianLibraryApi,
) : SongSource {
    private inline fun <T> call(crossinline block: suspend () -> T): T = try {
        runBlocking { block() }
    } catch (e: SongSourceException) {
        throw e
    } catch (e: ConnectionException) {
        throw when (val f = e.failure) {
            is ConnectionFailure.NoNetwork, is ConnectionFailure.Unreachable ->
                SongSourceException(SongSourceProblem.Unreachable, "Can't reach Librarian. Is Tailscale connected?")
            is ConnectionFailure.Unauthorised ->
                SongSourceException(SongSourceProblem.Unauthorised, "Librarian rejected the saved session.")
            is ConnectionFailure.Server ->
                if (f.code == 404) SongSourceException(SongSourceProblem.NotFound, "Librarian has no such item.")
                else SongSourceException(SongSourceProblem.Other, f.detail ?: "Librarian answered ${f.code}.")
            is ConnectionFailure.RateLimited ->
                SongSourceException(SongSourceProblem.Other, f.message)
            is ConnectionFailure.Certificate ->
                SongSourceException(SongSourceProblem.Other, f.message)
        }
    } catch (e: HttpException) {
        throw when (e.code()) {
            401, 403 -> SongSourceException(SongSourceProblem.Unauthorised, "Librarian rejected the saved session.")
            404 -> SongSourceException(SongSourceProblem.NotFound, "Librarian has no such item.")
            else -> SongSourceException(SongSourceProblem.Other, "Librarian answered ${e.code()}.")
        }
    } catch (e: IOException) {
        throw SongSourceException(SongSourceProblem.Unreachable, "Can't reach Librarian. Is Tailscale connected?")
    }

    private fun requireValidId(id: String) {
        if (!isValidSongId(id)) throw SongSourceException(SongSourceProblem.NotFound, "Librarian has no such item.")
    }

    override fun albumSongs(albumId: String): List<SongRef> {
        requireValidId(albumId)
        val page = call { api.album(artistKey = "_", albumKey = "_", id = albumId, enrich = false) }
        val info = page.sections.album.album
        val resolvedAlbumId = info?.id?.takeIf { it.isNotBlank() } ?: albumId
        return albumTracksToSongRefs(
            tracks = page.sections.tracks.items,
            albumId = resolvedAlbumId,
            albumName = info?.name.orEmpty(),
            artistName = info?.artist.orEmpty(),
            year = info?.year,
        )
    }

    override fun artistAlbumIds(artistId: String): List<String> {
        requireValidId(artistId)
        val page = call { api.artist(key = "_", id = artistId, enrich = false) }
        return page.sections.ownedAlbums.items.mapNotNull { it.id.takeIf(::isValidSongId) }
    }

    override fun playlists(): List<NavidromePlaylist> =
        call { api.playlists() }.items.map(::toNavidromePlaylist)

    override fun playlistSongs(playlistId: String): List<SongRef> {
        requireValidId(playlistId)
        val detail = call { api.playlist(playlistId) }
        return librarySongsToSongRefs(detail.tracks.orEmpty())
    }

    override fun createPlaylist(name: String, songIds: List<String>): NavidromePlaylist {
        val detail = call {
            api.createPlaylist(CreateLibraryPlaylist(name = name, trackIds = songIds.filter(::isValidSongId)))
        }
        return toNavidromePlaylist(detail)
    }

    override fun updatePlaylist(playlistId: String, name: String?, isPublic: Boolean?) {
        requireValidId(playlistId)
        if (name == null) {
            throw SongSourceException(SongSourceProblem.Other, "Changing playlist visibility is not supported.")
        }
        call { api.updatePlaylist(playlistId, UpdateLibraryPlaylist(name = name)) }
    }

    override fun deletePlaylist(playlistId: String) {
        requireValidId(playlistId)
        call { api.deletePlaylist(playlistId) }
    }

    companion object {
        fun toNavidromePlaylist(detail: LibraryPlaylistDetail): NavidromePlaylist = NavidromePlaylist(
            id = detail.id,
            name = detail.name.ifBlank { "Untitled playlist" },
            songCount = detail.trackCount,
            durationSec = detail.duration?.toInt() ?: 0,
            isPublic = detail.isPublic,
            changed = detail.changed?.ifBlank { null },
            coverArt = detail.artworkUrl?.ifBlank { null },
            isSmart = detail.comment.contains("smart", ignoreCase = true),
        )
    }
}
