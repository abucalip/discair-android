package app.discair.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class CoverColorSwatch(val hex: String, val label: String, val argb: Long) {
    Red("dc2626", "Red", 0xFFDC2626),
    Orange("ea580c", "Orange", 0xFFEA580C),
    Yellow("eab308", "Yellow", 0xFFEAB308),
    Green("16a34a", "Green", 0xFF16A34A),
    Blue("3b82f6", "Blue", 0xFF3B82F6),
    Purple("9333ea", "Purple", 0xFF9333EA),
    Pink("ec4899", "Pink", 0xFFEC4899),
    Black("18181b", "Black", 0xFF18181B),
    White("fafafa", "White", 0xFFFAFAFA),
    ;

    val talkBackLabel: String get() = "$label cover color"
}

@Serializable
enum class CoverColorState {
    @SerialName("ready") Ready,
    @SerialName("empty") Empty,
    @SerialName("unconfigured") Unconfigured,
    @SerialName("unavailable") Unavailable,
}

@Serializable
data class CoverColorResponse(
    val color: String = "",
    val state: CoverColorState,
    @SerialName("index_state") val indexState: String? = null,
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<CoverColorItem> = emptyList(),
)

@Serializable
data class CoverColorItem(
    @SerialName("release_mbid") val releaseMbid: String,
    val artist: String,
    val album: String,
    val rgb: List<Int>? = null,
    val distance: Double? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    val owned: Boolean? = null,
    @SerialName("album_id") val albumId: String? = null,
    @SerialName("artist_key") val artistKey: String = "",
    @SerialName("album_key") val albumKey: String = "",
) {
    val ownershipLabel: String?
        get() = when (owned) {
            true -> "In your library"
            false -> "Outside your library"
            null -> null
        }
}
