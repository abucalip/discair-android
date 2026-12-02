package app.discair.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.discair.model.CoverColorItem
import app.discair.model.CoverColorResponse
import app.discair.model.CoverColorState
import app.discair.model.CoverColorSwatch
import app.discair.ui.AlbumRoute
import app.discair.ui.LocalBottomClearance
import app.discair.ui.common.AlbumCover
import app.discair.ui.common.Cover
import app.discair.ui.common.FilterChip
import app.discair.ui.common.LoadView
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.Target
import app.discair.ui.common.rememberLoad
import app.discair.ui.common.routeKey

internal fun CoverColorItem.albumRoute() = AlbumRoute(
    key = if (artistKey.isNotBlank() && albumKey.isNotBlank()) "$artistKey/$albumKey" else routeKey(artist, album),
    artist = artist,
    name = album,
    id = albumId?.takeIf { owned == true && it.isNotBlank() },
)

internal fun coverColorStatusText(swatch: CoverColorSwatch, response: CoverColorResponse): String = when (response.state) {
    CoverColorState.Ready -> when (val n = response.items.size) {
        0 -> "No covers matched ${swatch.label.lowercase()}."
        1 -> "1 matching cover"
        else -> "$n matching covers"
    }
    CoverColorState.Empty -> "No covers matched ${swatch.label.lowercase()}."
    CoverColorState.Unconfigured -> "Add your ListenBrainz username and token in Settings, then reload results."
    CoverColorState.Unavailable -> "ListenBrainz cover search is unavailable. Try again."
}

internal fun coverColorActionLabel(state: CoverColorState): String =
    if (state == CoverColorState.Unavailable) "Try again" else "Reload results"

internal fun coverColorRowDescription(item: CoverColorItem): String =
    listOfNotNull(item.album, item.artist, item.ownershipLabel).joinToString(", ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CoverColorPage(onOpenAlbum: (AlbumRoute) -> Unit) {
    val repo = LocalRepository.current
    var selected by rememberSaveable { mutableStateOf<CoverColorSwatch?>(null) }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Choose a color to find matching album covers.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        FlowRow(
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CoverColorSwatch.entries.forEach { swatch ->
                FilterChip(
                    selected = selected == swatch,
                    onClick = { selected = swatch },
                    leadingIcon = {
                        Box(
                            Modifier.size(14.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.argb))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        )
                    },
                    label = { Text(swatch.label) },
                    modifier = Modifier.heightIn(min = Target)
                        .semantics { contentDescription = swatch.talkBackLabel },
                )
            }
        }
        val swatch = selected ?: return@Column
        // Drop the previous color's results immediately when a new swatch is chosen.
        key(repo, swatch) {
            val loaded = rememberLoad { repo.coverColor(swatch.hex) }
            LoadView(loaded) { response ->
                val statusText = coverColorStatusText(swatch, response)
                val actionLabel = coverColorActionLabel(response.state)
                if (response.state == CoverColorState.Ready && response.items.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        OutlinedButton(onClick = loaded.reload, Modifier.heightIn(min = Target)) {
                            Text(actionLabel)
                        }
                    }
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBottomClearance.current + 16.dp),
                    ) {
                        items(response.items, key = CoverColorItem::releaseMbid) { item ->
                            val route = item.albumRoute()
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = Target)
                                    .clickable(role = Role.Button) { onOpenAlbum(route) }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = coverColorRowDescription(item)
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val directCover = item.coverUrl?.takeIf { it.isNotBlank() }
                                if (directCover != null) {
                                    Cover(directCover, Modifier.size(56.dp))
                                } else {
                                    AlbumCover(item.artist, item.album, route.id?.let { "/api/owned/artwork/$it" }, Modifier.size(56.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(item.album, style = MaterialTheme.typography.titleMedium)
                                    Text(item.artist, style = MaterialTheme.typography.bodyMedium)
                                    item.ownershipLabel?.let { label ->
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(statusText)
                        OutlinedButton(onClick = loaded.reload, Modifier.heightIn(min = Target)) {
                            Text(actionLabel)
                        }
                    }
                }
            }
        }
    }
}
