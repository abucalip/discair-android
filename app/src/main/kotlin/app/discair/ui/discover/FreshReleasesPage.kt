package app.discair.ui.discover

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.discair.model.FreshRelease
import app.discair.model.FreshReleaseState
import app.discair.model.FreshReleaseType
import app.discair.model.FreshReleaseView
import app.discair.ui.AlbumRoute
import app.discair.ui.LocalBottomClearance
import app.discair.ui.common.AlbumCover
import app.discair.ui.common.FilterChip
import app.discair.ui.common.LoadView
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.Target
import app.discair.ui.common.rememberLoad
import app.discair.ui.common.routeKey

internal fun FreshRelease.albumRoute() = AlbumRoute(
    // The album endpoint checks the library by key before using the provider MBID.
    key = routeKey(artist, if (owned == true) album else releaseGroupMbid),
    artist = artist,
    name = album,
    id = albumId.takeIf { owned == true },
    year = releaseDate.substringBefore('-').toIntOrNull(),
    mbid = releaseGroupMbid,
    browseOnly = upcoming || (owned != true && !acquisitionAvailable),
)

@Composable
internal fun FreshReleasesPage(view: FreshReleaseView, onOpenAlbum: (AlbumRoute) -> Unit) {
    val repo = LocalRepository.current
    var type by rememberSaveable { mutableStateOf(FreshReleaseType.All) }
    FlowRow(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FreshReleaseType.entries.forEach { option ->
            FilterChip(
                selected = type == option,
                onClick = { type = option },
                label = { Text(option.label) },
                modifier = Modifier.heightIn(min = Target),
            )
        }
    }
    // Drop the previous rows immediately when either filter changes.
    key(repo, view, type) {
        val loaded = rememberLoad { repo.freshReleases(view, type) }
        LoadView(loaded) { response ->
            when (response.state) {
                FreshReleaseState.Ready -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBottomClearance.current + 16.dp),
                ) {
                    items(response.items, key = FreshRelease::releaseGroupMbid) { release ->
                        val route = release.albumRoute()
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = Target)
                                .clickable(role = Role.Button) { onOpenAlbum(route) }.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val cover = route.id?.let { "/api/owned/artwork/$it" }
                            AlbumCover(release.artist, release.album, cover, Modifier.size(56.dp), rgid = route.mbid)
                            Column(Modifier.weight(1f)) {
                                Text(release.album, style = MaterialTheme.typography.titleMedium)
                                Text(release.artist, style = MaterialTheme.typography.bodyMedium)
                                val status = if (release.upcoming && release.owned == true) "${release.label} · Upcoming" else release.label
                                Text(
                                    "${release.primaryType} · $status · ${release.releaseDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                else -> Column(
                    Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(when (response.state) {
                        FreshReleaseState.Empty -> "No ${view.parameter} releases found."
                        FreshReleaseState.Unconfigured -> "Connect ListenBrainz in Settings or choose MusicBrainz."
                        else -> "ListenBrainz releases are unavailable. Try again or choose MusicBrainz."
                    })
                    if (response.state == FreshReleaseState.Unavailable) {
                        OutlinedButton(onClick = loaded.reload, Modifier.heightIn(min = Target)) { Text("Try again") }
                    }
                }
            }
        }
    }
}
