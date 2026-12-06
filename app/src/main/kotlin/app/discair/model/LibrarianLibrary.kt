package app.discair.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Playback-ready track from the library index, artist detail, or a playlist. */
@Serializable
data class LibrarySong(
    val id: String? = null,
    @SerialName("navidrome_id") val navidromeId: String,
    val title: String,
    val artist: String? = null,
    @SerialName("artist_key") val artistKey: String? = null,
    val album: String? = null,
    @SerialName("album_id") val albumId: String? = null,
    @SerialName("album_key") val albumKey: String? = null,
    @SerialName("album_artist_key") val albumArtistKey: String? = null,
    val year: Int? = null,
    val added: String? = null,
    val duration: Int? = null,
    @SerialName("bit_rate") val bitRate: Int? = null,
    val suffix: String? = null,
    @SerialName("sampling_rate") val samplingRate: Int? = null,
    @SerialName("bit_depth") val bitDepth: Int? = null,
    @SerialName("track_number") val trackNumber: Int? = null,
    @SerialName("disc_number") val discNumber: Int? = null,
    @SerialName("artwork_url") val artworkUrl: String? = null,
)

@Serializable
data class LibraryPlaylists(val items: List<LibraryPlaylistDetail>)

@Serializable
data class LibraryPlaylistDetail(
    val id: String,
    val name: String,
    val owner: String,
    val comment: String,
    @SerialName("public") val isPublic: Boolean,
    @SerialName("track_count") val trackCount: Int,
    val duration: Double? = null,
    val changed: String? = null,
    @SerialName("artwork_url") val artworkUrl: String? = null,
    /** Present on detail and write responses, including an empty playlist. */
    val tracks: List<LibrarySong>? = null,
)

@Serializable
data class CreateLibraryPlaylist(
    val name: String,
    @SerialName("track_ids") val trackIds: List<String> = emptyList(),
)

@Serializable
data class UpdateLibraryPlaylist(
    val name: String? = null,
    @SerialName("track_ids") val trackIds: List<String>? = null,
) {
    init {
        require(name != null || trackIds != null)
    }
}
