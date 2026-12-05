package app.discair.player

import app.discair.net.Subsonic
import java.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** One song as Navidrome lists it. Only songs in the owner's library can come from here. */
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

/** One playlist as Navidrome lists it via `getPlaylists`. */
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

/** Where the song ids come from. The web album page carries none, so the app asks Navidrome directly (contract 5.1). */
interface SongSource {
    /** The album's songs in play order. Throws [SongSourceException]. */
    fun albumSongs(albumId: String): List<SongRef>

    /** The ids of the artist's albums in Navidrome's order. Throws [SongSourceException]. */
    fun artistAlbumIds(artistId: String): List<String>

    /** Playlists from Navidrome (`getPlaylists`). */
    fun playlists(): List<NavidromePlaylist> = emptyList()

    /** A playlist's songs in playlist order (`getPlaylist`). */
    fun playlistSongs(playlistId: String): List<SongRef> = emptyList()

    /** Creates a playlist on Navidrome (`createPlaylist`). */
    fun createPlaylist(name: String, songIds: List<String> = emptyList()): NavidromePlaylist =
        throw UnsupportedOperationException()

    /** Updates playlist metadata (`updatePlaylist`). */
    fun updatePlaylist(playlistId: String, name: String? = null, isPublic: Boolean? = null): Unit =
        throw UnsupportedOperationException()

    /** Deletes a playlist on Navidrome (`deletePlaylist`). */
    fun deletePlaylist(playlistId: String): Unit = throw UnsupportedOperationException()
}

object SubsonicParse {
    private val json = Json { ignoreUnknownKeys = true }
    private val AUTH = setOf(40, 41, 44, 50)

    private fun root(body: String): JsonObject {
        val root = try {
            json.parseToJsonElement(body).jsonObject["subsonic-response"] as? JsonObject
        } catch (e: Exception) {
            null
        } ?: throw SongSourceException(SongSourceProblem.Other, "That address did not answer like Navidrome.")
        if (root["status"]?.jsonPrimitive?.contentOrNull != "ok") {
            val code = (root["error"] as? JsonObject)?.get("code")?.jsonPrimitive?.intOrNull
            throw when {
                code in AUTH -> SongSourceException(SongSourceProblem.Unauthorised, "Navidrome rejected the saved login.")
                code == 70 -> SongSourceException(SongSourceProblem.NotFound, "Navidrome has no such item.")
                else -> SongSourceException(SongSourceProblem.Other, "Navidrome could not answer.")
            }
        }
        return root
    }

    private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()
    private fun JsonObject.number(key: String) = this[key]?.jsonPrimitive?.intOrNull

    private fun songRef(s: JsonObject, album: JsonObject?): SongRef? {
        val id = s.text("id")
        if (!isValidSongId(id)) return null
        val fallback = album ?: JsonObject(emptyMap())
        return run {
            SongRef(
                id = id, title = s.text("title"), artist = s.text("artist").ifBlank { fallback.text("artist") },
                album = s.text("album").ifBlank { fallback.text("name") }, albumId = s.text("albumId").ifBlank { fallback.text("id") },
                track = s.number("track"), disc = s.number("discNumber"), durationSec = s.number("duration") ?: 0,
                year = (s.number("year") ?: fallback.number("year"))?.takeIf { it > 0 },
                bitRateKbps = s.number("bitRate")?.takeIf { it > 0 }, suffix = s.text("suffix"),
                bitDepth = s.number("bitDepth")?.takeIf { it > 0 }, samplingRateHz = s.number("samplingRate")?.takeIf { it > 0 },
            )
        }
    }

    fun albumSongs(body: String): List<SongRef> {
        val album = root(body)["album"] as? JsonObject ?: return emptyList()
        val songs = (album["song"] as? JsonArray)?.map { it.jsonObject } ?: return emptyList()
        return songs.mapNotNull { songRef(it, album) }.sortedWith(compareBy({ it.disc ?: 1 }, { it.track ?: Int.MAX_VALUE }, { it.title.lowercase() }))
    }

    fun artistAlbumIds(body: String): List<String> {
        val artist = root(body)["artist"] as? JsonObject ?: return emptyList()
        return (artist["album"] as? JsonArray)?.mapNotNull { it.jsonObject.text("id").takeIf(::isValidSongId) }.orEmpty()
    }

    private fun JsonObject.bool(key: String) = this[key]?.jsonPrimitive?.booleanOrNull

    fun playlists(body: String): List<NavidromePlaylist> {
        val wrapper = root(body)["playlists"] as? JsonObject ?: return emptyList()
        val list = (wrapper["playlist"] as? JsonArray)?.map { it.jsonObject } ?: return emptyList()
        return list.mapNotNull { p ->
            val id = p.text("id")
            if (!isValidSongId(id)) return@mapNotNull null
            val comment = p.text("comment")
            NavidromePlaylist(
                id = id,
                name = p.text("name").ifBlank { "Untitled playlist" },
                songCount = p.number("songCount") ?: 0,
                durationSec = p.number("duration") ?: 0,
                isPublic = p.bool("public") ?: false,
                changed = p.text("changed").ifBlank { p.text("created").ifBlank { null } },
                coverArt = p.text("coverArt").ifBlank { null },
                isSmart = p.bool("smart") == true || comment.contains("smart", ignoreCase = true),
            )
        }
    }

    fun playlistSongs(body: String): List<SongRef> {
        val playlist = root(body)["playlist"] as? JsonObject ?: return emptyList()
        val entries = (playlist["entry"] as? JsonArray)?.map { it.jsonObject } ?: return emptyList()
        return entries.mapNotNull { songRef(it, null) }
    }

    fun createdPlaylist(body: String, fallbackName: String): NavidromePlaylist {
        val p = root(body)["playlist"] as? JsonObject
        val id = p?.text("id")?.takeIf(::isValidSongId) ?: ""
        return NavidromePlaylist(
            id = id,
            name = p?.text("name")?.ifBlank { fallbackName } ?: fallbackName,
            songCount = p?.number("songCount") ?: 0,
            durationSec = p?.number("duration") ?: 0,
            isPublic = p?.bool("public") ?: false,
            changed = p?.text("changed")?.ifBlank { null },
            coverArt = p?.text("coverArt")?.ifBlank { null },
        )
    }
}

/** Reads album and artist listings from Navidrome with the login saved on the device. */
class SubsonicSongSource(
    private val http: OkHttpClient,
    private val login: () -> Triple<String, String, String>,
    private val newSalt: () -> String = { java.util.UUID.randomUUID().toString().replace("-", "").take(12) },
) : SongSource {
    private fun url(call: String, params: List<Pair<String, String>> = emptyList()): HttpUrl {
        val (base, user, password) = login()
        val parsed = base.toHttpUrlOrNull()?.takeIf { it.isHttps }
            ?: throw SongSourceException(SongSourceProblem.Other, "The Navidrome address is not set.")
        val salt = newSalt()
        val builder = parsed.newBuilder().addPathSegments("rest/$call")
            .addQueryParameter("u", user).addQueryParameter("t", Subsonic.token(password, salt)).addQueryParameter("s", salt)
            .addQueryParameter("v", Subsonic.API_VERSION).addQueryParameter("c", Subsonic.CLIENT).addQueryParameter("f", "json")
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build()
    }

    private fun get(call: String, params: List<Pair<String, String>> = emptyList()): String {
        val client = http.newBuilder().followRedirects(false).followSslRedirects(false).build()
        try {
            client.newCall(Request.Builder().url(url(call, params)).get().build()).execute().use { response ->
                if (response.code == 401 || response.code == 403) throw SongSourceException(SongSourceProblem.Unauthorised, "Navidrome rejected the saved login.")
                if (!response.isSuccessful) throw SongSourceException(SongSourceProblem.Other, "Navidrome answered ${response.code}.")
                return response.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw SongSourceException(SongSourceProblem.Unreachable, "Can't reach Navidrome. Is Tailscale connected?")
        }
    }

    private fun getById(call: String, id: String): String {
        if (!isValidSongId(id)) throw SongSourceException(SongSourceProblem.NotFound, "Navidrome has no such item.")
        return get(call, listOf("id" to id))
    }

    override fun albumSongs(albumId: String) = SubsonicParse.albumSongs(getById("getAlbum", albumId))
    override fun artistAlbumIds(artistId: String) = SubsonicParse.artistAlbumIds(getById("getArtist", artistId))
    override fun playlists() = SubsonicParse.playlists(get("getPlaylists"))
    override fun playlistSongs(playlistId: String) = SubsonicParse.playlistSongs(getById("getPlaylist", playlistId))
    override fun createPlaylist(name: String, songIds: List<String>): NavidromePlaylist {
        val params = buildList {
            add("name" to name)
            songIds.filter(::isValidSongId).forEach { add("songId" to it) }
        }
        return SubsonicParse.createdPlaylist(get("createPlaylist", params), name)
    }
    override fun updatePlaylist(playlistId: String, name: String?, isPublic: Boolean?) {
        if (!isValidSongId(playlistId)) throw SongSourceException(SongSourceProblem.NotFound, "Navidrome has no such item.")
        val params = buildList {
            add("playlistId" to playlistId)
            if (name != null) add("name" to name)
            if (isPublic != null) add("public" to isPublic.toString())
        }
        SubsonicParse.playlists(get("updatePlaylist", params))
    }
    override fun deletePlaylist(playlistId: String) {
        getById("deletePlaylist", playlistId)
    }
}
