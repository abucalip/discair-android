package app.discair.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RadioMixRequest(
    val kind: String,
    @SerialName("artist_mbid") val artistMbid: String? = null,
    val tag: String? = null,
    val familiarity: String = "familiar",
    val mode: String = "easy",
)

@Serializable
data class PinRadioMixRequest(
    val title: String? = null,
    @SerialName("auto_export") val autoExport: Boolean = true,
)

@Serializable
data class SavedRadioMix(
    @SerialName("preview_id") val previewId: String,
    val kind: String = "discovery",
    val title: String = "Saved Mix",
    @SerialName("created_at") val createdAt: Double? = null,
    @SerialName("pinned_at") val pinnedAt: Double? = null,
    val pinned: Boolean = true,
    @SerialName("auto_export") val autoExport: Boolean = true,
    val saved: Boolean = false,
    @SerialName("playlist_id") val playlistId: String? = null,
    val status: String = "collecting",
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("owned_count") val ownedCount: Int? = null,
    @SerialName("missing_count") val missingCount: Int? = null,
) {
    val statusLabel: String get() = radioMixStatusLabel(status, ownedCount, totalCount)
}

@Serializable
data class SavedRadioMixList(
    val items: List<SavedRadioMix> = emptyList(),
    @SerialName("index_state") val indexState: String? = null,
)

@Serializable
data class ExportRadioMixResult(
    val state: String,
    @SerialName("playlist_id") val playlistId: String,
    @SerialName("saved_count") val savedCount: Int,
)

@Serializable
data class DeleteRadioMixResult(
    val deleted: Boolean,
    @SerialName("preview_id") val previewId: String,
)

fun radioMixStatusLabel(status: String?, ownedCount: Int?, totalCount: Int): String = when (status) {
    "exported" -> "Exported to Navidrome"
    "ready" -> "Ready · ${ownedCount ?: totalCount} of $totalCount owned"
    else -> if (ownedCount != null) "Collecting · $ownedCount of $totalCount owned" else "Collecting · $totalCount tracks"
}

@Serializable
data class RadioMix(
    val state: String,
    @SerialName("preview_id") val previewId: String? = null,
    val kind: String = "discovery",
    val title: String = "Discovery Mix",
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("owned_count") val ownedCount: Int? = null,
    @SerialName("missing_count") val missingCount: Int? = null,
    val pinned: Boolean = false,
    @SerialName("pinned_at") val pinnedAt: Double? = null,
    @SerialName("auto_export") val autoExport: Boolean = false,
    val saved: Boolean = false,
    @SerialName("playlist_id") val playlistId: String? = null,
    val status: String? = null,
    val tracks: List<InboxTrack> = emptyList(),
) {
    // Reuse the ordered, confirmed-ownership playback projection; source positions retain repeats.
    fun edition() = InboxEdition(0, title, if (kind == "artist") "artist_radio" else "discovery_mix", null, totalCount, ownedCount, tracks)

    fun playbackItems() = if (state == "ready") edition().playbackItems() else emptyList()

    val statusLabel: String get() = radioMixStatusLabel(status, ownedCount, totalCount)

    val explanation: String get() = when (state) {
        "unconfigured" -> "Connect ListenBrainz in Settings to generate mixes."
        "index_unavailable" -> "Library ownership is unavailable. Try again after the library finishes indexing."
        "empty" -> "No tracks matched this mix. Try another seed or setting."
        else -> "This mix is unavailable. Try again later."
    }
}
