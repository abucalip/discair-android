package app.discair.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class FreshReleaseView(val parameter: String, val label: String) {
    Personal("personal", "Personal"),
    Upcoming("upcoming", "Upcoming"),
}

enum class FreshReleaseType(val parameter: String?, val label: String) {
    All(null, "All types"),
    Album("Album", "Albums"),
    EP("EP", "EPs"),
    Single("Single", "Singles"),
}

@Serializable
enum class FreshReleaseState {
    @SerialName("ready") Ready,
    @SerialName("empty") Empty,
    @SerialName("unconfigured") Unconfigured,
    @SerialName("unavailable") Unavailable,
}

@Serializable
data class FreshReleases(
    val state: FreshReleaseState,
    val items: List<FreshRelease> = emptyList(),
)

@Serializable
data class FreshRelease(
    @SerialName("release_group_mbid") val releaseGroupMbid: String,
    val artist: String,
    val album: String,
    @SerialName("release_date") val releaseDate: String,
    @SerialName("primary_type") val primaryType: String,
    val upcoming: Boolean,
    val owned: Boolean?,
    @SerialName("album_id") val albumId: String?,
    val label: String,
    @SerialName("acquisition_available") val acquisitionAvailable: Boolean = false,
)
