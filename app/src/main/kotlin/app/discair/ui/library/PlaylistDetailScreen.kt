package app.discair.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.discair.model.formatPlaylistDuration
import app.discair.net.classifyException
import app.discair.player.SongRef
import app.discair.ui.LocalBottomClearance
import app.discair.ui.PlaylistDetailRoute
import app.discair.ui.common.BackBar
import app.discair.ui.common.Button
import app.discair.ui.common.DropdownMenu
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.OutlinedTextField
import app.discair.ui.common.RowDivider
import app.discair.ui.common.Target
import app.discair.ui.common.plural
import app.discair.ui.player.LocalPlayActions
import app.discair.ui.theme.LocalPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PlaylistDetailScreen(
    route: PlaylistDetailRoute,
    onBack: () -> Unit,
) {
    val play = LocalPlayActions.current
    val source = play.songSource
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var title by remember(route.id) { mutableStateOf(route.title.ifBlank { "Playlist" }) }
    var isPublic by remember(route.id) { mutableStateOf(route.isPublic) }
    var songs by remember(route.id) { mutableStateOf<List<SongRef>>(emptyList()) }
    var loading by remember(route.id) { mutableStateOf(true) }
    var error by remember(route.id) { mutableStateOf<String?>(null) }
    var notice by remember(route.id) { mutableStateOf<String?>(null) }
    var reloadTick by remember(route.id) { mutableIntStateOf(0) }

    var menuOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }

    LaunchedEffect(route.id, reloadTick) {
        loading = true
        error = null
        try {
            songs = withContext(Dispatchers.IO) { source.playlistSongs(route.id) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = classifyException(e, networkAvailable = true).message
        } finally {
            loading = false
        }
    }

    val totalDurationSec = remember(songs) { songs.sumOf { it.durationSec } }
    val metaLine = remember(songs.size, totalDurationSec, route.isSmart) {
        val count = plural(songs.size, "track", "tracks")
        val dur = formatPlaylistDuration(totalDurationSec)
        val parts = buildList {
            add(count)
            if (dur.isNotEmpty()) add(dur)
            if (route.isSmart) add("Smart")
        }
        parts.joinToString(" · ")
    }

    Column(Modifier.fillMaxSize().background(p.ink).statusBarsPadding()) {
        BackBar(onBack, "Playlists")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = LocalBottomClearance.current + 16.dp),
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        title,
                        color = p.text,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (!loading || songs.isNotEmpty()) {
                        Text(metaLine, color = p.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { play.playPlaylistSongs(songs, startIndex = 0, shuffle = false) },
                            enabled = songs.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 44.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = { play.playPlaylistSongs(songs, shuffle = true) },
                            enabled = songs.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 44.dp),
                        ) {
                            Text("Shuffle")
                        }
                        Spacer(Modifier.weight(1f))
                        Box {
                            Box(
                                Modifier
                                    .size(Target)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { menuOpen = true }
                                    .semantics { contentDescription = "More options for $title" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Play next") },
                                    enabled = songs.isNotEmpty(),
                                    onClick = { menuOpen = false; play.queuePlaylist(route.id, next = true) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Add to queue") },
                                    enabled = songs.isNotEmpty(),
                                    onClick = { menuOpen = false; play.queuePlaylist(route.id, next = false) },
                                )
                                if (!route.isSmart) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        onClick = { menuOpen = false; renameOpen = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isPublic) "Make private" else "Make public") },
                                        onClick = {
                                            menuOpen = false
                                            val nextPublic = !isPublic
                                            scope.launch {
                                                try {
                                                    withContext(Dispatchers.IO) {
                                                        source.updatePlaylist(route.id, isPublic = nextPublic)
                                                    }
                                                    isPublic = nextPublic
                                                    notice = if (nextPublic) "Playlist is now public." else "Playlist is now private."
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (e: Exception) {
                                                    notice = e.message ?: "Couldn't update visibility."
                                                }
                                            }
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Duplicate playlist") },
                                    onClick = {
                                        menuOpen = false
                                        scope.launch {
                                            try {
                                                val copyName = "$title (Copy)"
                                                withContext(Dispatchers.IO) {
                                                    source.createPlaylist(copyName, songs.map { it.id })
                                                }
                                                notice = "Duplicated as \"$copyName\"."
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                notice = e.message ?: "Couldn't duplicate playlist."
                                            }
                                        }
                                    },
                                )
                                if (!route.isSmart) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Delete playlist…", color = MaterialTheme.colorScheme.error) },
                                        onClick = { menuOpen = false; deleteOpen = true },
                                    )
                                }
                            }
                        }
                    }
                    notice?.let {
                        Text(it, color = p.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            when {
                loading && songs.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Loading tracks…", color = p.textMuted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                error != null && songs.isEmpty() -> item {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(error ?: "Couldn't load playlist.", color = p.textMuted, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { reloadTick++ }) { Text("Retry") }
                    }
                }
                songs.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("This playlist has no tracks yet.", color = p.textMuted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                else -> itemsIndexed(songs, key = { idx, song -> "${song.id}:$idx" }) { index, song ->
                    PlaylistTrackRow(
                        position = index + 1,
                        song = song,
                        onClick = { play.playPlaylistSongs(songs, startIndex = index, shuffle = false) },
                    )
                    if (index < songs.lastIndex) {
                        RowDivider(Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }

    if (renameOpen) {
        var draft by remember(title) { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(100) },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        val trimmed = draft.trim()
                        renameOpen = false
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { source.updatePlaylist(route.id, name = trimmed) }
                                title = trimmed
                                notice = "Renamed to \"$trimmed\"."
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                notice = e.message ?: "Couldn't rename playlist."
                            }
                        }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) { Text("Cancel") }
            },
        )
    }

    if (deleteOpen) {
        AlertDialog(
            onDismissRequest = { deleteOpen = false },
            title = { Text("Delete “$title”?") },
            text = { Text("This removes the playlist from Navidrome. The tracks in your library will not be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteOpen = false
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { source.deletePlaylist(route.id) }
                                onBack()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                notice = e.message ?: "Couldn't delete playlist."
                            }
                        }
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteOpen = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PlaylistTrackRow(
    position: Int,
    song: SongRef,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val subtitle = buildList {
        if (song.artist.isNotBlank()) add(song.artist)
        if (song.album.isNotBlank()) add(song.album)
    }.joinToString(" · ")
    val duration = formatTrackDuration(song.durationSec)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            position.toString(),
            color = p.textMuted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(24.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                color = p.text,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = p.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (duration.isNotEmpty()) {
            Text(duration, color = p.textMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal fun formatTrackDuration(durationSec: Int): String {
    if (durationSec <= 0) return ""
    val mins = durationSec / 60
    val secs = durationSec % 60
    return "%d:%02d".format(mins, secs)
}
