package app.discair.model

import java.time.Instant

/** Filter chips for the Library Playlists tab. */
enum class PlaylistSource(val label: String) {
    All("All"),
    Navidrome("Navidrome"),
    Smart("Smart"),
    RadioMix("Radio Mix"),
    Inbox("Inbox"),
}

/** Sort fields for the Library Playlists tab. */
enum class PlaylistSort(val label: String, val startsDescending: Boolean) {
    Updated("Updated", true),
    Name("Name", false),
    Tracks("Tracks", true),
    Duration("Duration", true),
}

/** Unified playlist row/card item presented in Library -> Playlists. */
data class LibraryPlaylistItem(
    val id: String,
    val title: String,
    val source: PlaylistSource,
    val trackCount: Int,
    val ownedCount: Int? = null,
    val missingCount: Int? = null,
    val durationSec: Int = 0,
    val updatedAtEpochSec: Long = 0L,
    val isPublic: Boolean = false,
    val statusLabel: String? = null,
    val coverArtId: String? = null,
    val navidromeId: String? = null,
    val previewId: String? = null,
    val editionId: Long? = null,
) {
    val canEditMetadata: Boolean
        get() = source == PlaylistSource.Navidrome && navidromeId != null

    val canDelete: Boolean
        get() = (source == PlaylistSource.Navidrome && navidromeId != null) ||
            (source == PlaylistSource.RadioMix && previewId != null)
}

fun formatPlaylistDuration(durationSec: Int): String {
    if (durationSec <= 0) return ""
    val totalMin = durationSec / 60
    val hours = totalMin / 60
    val mins = totalMin % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        totalMin > 0 -> "${totalMin}m"
        else -> "<1m"
    }
}

fun parseIsoEpochSec(value: String?): Long {
    if (value.isNullOrBlank()) return 0L
    return runCatching { Instant.parse(value).epochSecond }.getOrDefault(0L)
}

fun filterAndSortPlaylists(
    items: List<LibraryPlaylistItem>,
    query: String,
    filter: PlaylistSource,
    sort: PlaylistSort,
    descending: Boolean,
): List<LibraryPlaylistItem> {
    val q = query.trim().lowercase()
    val filtered = items.filter { item ->
        val matchesFilter = filter == PlaylistSource.All || item.source == filter
        val matchesQuery = q.isEmpty() ||
            item.title.lowercase().contains(q) ||
            item.source.label.lowercase().contains(q)
        matchesFilter && matchesQuery
    }
    val comparator = when (sort) {
        PlaylistSort.Name -> compareBy<LibraryPlaylistItem> { it.title.lowercase() }
        PlaylistSort.Tracks -> compareBy<LibraryPlaylistItem> { it.trackCount }.thenBy { it.title.lowercase() }
        PlaylistSort.Duration -> compareBy<LibraryPlaylistItem> { it.durationSec }.thenBy { it.title.lowercase() }
        PlaylistSort.Updated -> compareBy<LibraryPlaylistItem> { it.updatedAtEpochSec }.thenBy { it.title.lowercase() }
    }
    return if (descending) filtered.sortedWith(comparator.reversed()) else filtered.sortedWith(comparator)
}

fun SavedRadioMix.toLibraryPlaylistItem(): LibraryPlaylistItem = LibraryPlaylistItem(
    id = "mix:$previewId",
    title = title.ifBlank { "Saved Mix" },
    source = PlaylistSource.RadioMix,
    trackCount = totalCount,
    ownedCount = ownedCount,
    missingCount = missingCount,
    updatedAtEpochSec = (pinnedAt ?: createdAt ?: 0.0).toLong(),
    statusLabel = statusLabel,
    previewId = previewId,
    navidromeId = playlistId,
)

fun InboxEdition.toLibraryPlaylistItem(): LibraryPlaylistItem = LibraryPlaylistItem(
    id = "inbox:$id",
    title = displayTitle,
    source = PlaylistSource.Inbox,
    trackCount = totalCount,
    ownedCount = ownedCount,
    missingCount = ownedCount?.let { (totalCount - it).coerceAtLeast(0) },
    updatedAtEpochSec = parseIsoEpochSec(generatedAt),
    statusLabel = ownedCount?.let { "$it of $totalCount owned" },
    editionId = id,
)
