package app.discair.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.discair.model.LibraryPlaylistItem
import app.discair.model.PlaylistSource
import app.discair.model.formatPlaylistDuration
import app.discair.ui.LocalBottomClearance
import app.discair.ui.common.DropdownMenu
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OutlinedTextField
import app.discair.ui.common.Target
import app.discair.ui.common.plural
import app.discair.ui.player.LocalPlayActions
import app.discair.ui.theme.Ink
import app.discair.ui.theme.Layout
import app.discair.ui.theme.LocalPalette
import app.discair.ui.theme.themeShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Theme-aware styling contract for the Library Playlists tab so each theme
 * (Standard, Bento, Flow, CoverStack, Gallery, Index) applies its own colors,
 * typography, shapes, and icons.
 */
data class PlaylistThemeStyle(
    val surface: Color,
    val raised: Color,
    val border: Color,
    val text: Color,
    val mutedText: Color,
    val accent: Color,
    val accentText: Color,
    val onAccent: Color,
    val selectedChipBg: Color,
    val selectedChipText: Color,
    val danger: Color,
    val titleStyle: TextStyle,
    val metaStyle: TextStyle,
    val chipStyle: TextStyle,
    val cardShape: Shape,
    val chipShape: Shape,
    val pillShape: Shape,
    val artShape: Shape,
    val horizontalPadding: Dp = 16.dp,
    val playIcon: ImageVector = Icons.Filled.PlayArrow,
    val moreIcon: ImageVector = Icons.Filled.MoreVert,
    val addIcon: ImageVector = Icons.Filled.Add,
)

@Composable
fun defaultPlaylistThemeStyle(): PlaylistThemeStyle {
    val p = LocalPalette.current
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val controlPalette = p.layout in listOf(Layout.Gallery, Layout.Index, Layout.Bento)
    val chipShape = when (p.layout) {
        Layout.Gallery -> themeShape(2.dp)
        Layout.Index -> themeShape(4.dp)
        Layout.CoverStack -> themeShape(6.dp)
        Layout.Flow -> themeShape(12.dp)
        else -> themeShape(999.dp)
    }
    val pillShape = when (p.layout) {
        Layout.Gallery, Layout.Index -> themeShape(2.dp)
        Layout.CoverStack -> themeShape(4.dp)
        Layout.Bento -> themeShape(8.dp)
        else -> themeShape(6.dp)
    }
    val cardShape = when (p.layout) {
        Layout.Gallery, Layout.Index -> themeShape(2.dp)
        Layout.CoverStack -> themeShape(8.dp)
        Layout.Bento -> themeShape(18.dp)
        else -> themeShape(14.dp)
    }
    val artShape = when (p.layout) {
        Layout.Gallery, Layout.Index -> themeShape(2.dp)
        Layout.CoverStack -> themeShape(6.dp)
        Layout.Bento -> themeShape(14.dp)
        else -> themeShape(10.dp)
    }
    return PlaylistThemeStyle(
        surface = p.surface,
        raised = p.raised,
        border = p.edge,
        text = p.text,
        mutedText = p.textMuted,
        accent = p.accent,
        accentText = Ink.AccentText,
        onAccent = p.onAccent,
        selectedChipBg = if (controlPalette) p.control else p.accent,
        selectedChipText = if (controlPalette) p.onControl else p.onAccent,
        danger = cs.error,
        titleStyle = ty.titleSmall,
        metaStyle = ty.bodySmall,
        chipStyle = ty.bodySmall,
        cardShape = cardShape,
        chipShape = chipShape,
        pillShape = pillShape,
        artShape = artShape,
    )
}

/**
 * Renders the Library -> Playlists tab in either 2-column grid mode (Bento, Flow)
 * or compact list mode (Standard, CoverStack, Gallery, Index).
 */
@Composable
internal fun LibraryPlaylistsContent(
    state: LibraryState,
    model: LibraryViewModel,
    useGrid: Boolean,
    style: PlaylistThemeStyle = defaultPlaylistThemeStyle(),
    onOpenPlaylist: (LibraryPlaylistItem) -> Unit = {},
    onOpenInboxEdition: (Long) -> Unit = {},
    onOpenRadioMix: (String) -> Unit = {},
    onMessage: (String) -> Unit = {},
) {
    val play = LocalPlayActions.current
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()

    var createOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<LibraryPlaylistItem?>(null) }
    var deleteTarget by remember { mutableStateOf<LibraryPlaylistItem?>(null) }

    LaunchedEffect(state.playlistMessage) {
        state.playlistMessage?.let {
            onMessage(it)
            model.clearPlaylistMessage()
        }
    }

    fun playItem(item: LibraryPlaylistItem, shuffle: Boolean = false) {
        when {
            item.navidromeId != null -> play.playPlaylist(item.navidromeId, shuffle = shuffle)
            item.previewId != null -> scope.launch {
                try {
                    val items = withContext(Dispatchers.IO) { repo.radioMix(item.previewId).playbackItems() }
                    play.playOrderedItems(items, shuffle = shuffle)
                } catch (_: Exception) {
                    onMessage("Couldn't load tracks for \"${item.title}\".")
                }
            }
            item.editionId != null -> scope.launch {
                try {
                    val items = withContext(Dispatchers.IO) { repo.inboxEdition(item.editionId).playbackItems() }
                    play.playOrderedItems(items, shuffle = shuffle)
                } catch (_: Exception) {
                    onMessage("Couldn't load tracks for \"${item.title}\".")
                }
            }
        }
    }

    fun queueItem(item: LibraryPlaylistItem, next: Boolean) {
        when {
            item.navidromeId != null -> play.queuePlaylist(item.navidromeId, next = next)
            item.previewId != null -> scope.launch {
                try {
                    val items = withContext(Dispatchers.IO) { repo.radioMix(item.previewId).playbackItems() }
                    play.queueOrderedItems(items, next = next)
                } catch (_: Exception) {
                    onMessage("Couldn't queue \"${item.title}\".")
                }
            }
            item.editionId != null -> scope.launch {
                try {
                    val items = withContext(Dispatchers.IO) { repo.inboxEdition(item.editionId).playbackItems() }
                    play.queueOrderedItems(items, next = next)
                } catch (_: Exception) {
                    onMessage("Couldn't queue \"${item.title}\".")
                }
            }
        }
    }

    fun openItem(item: LibraryPlaylistItem) {
        when {
            item.editionId != null -> onOpenInboxEdition(item.editionId)
            item.previewId != null -> onOpenRadioMix(item.previewId)
            item.navidromeId != null -> onOpenPlaylist(item)
            else -> playItem(item, shuffle = false)
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Filter tag chips + "+ New" button
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = style.horizontalPadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlaylistSource.entries.forEach { source ->
                val selected = state.playlistFilter == source
                Box(
                    Modifier
                        .heightIn(min = 36.dp)
                        .clip(style.chipShape)
                        .background(if (selected) style.selectedChipBg else style.surface)
                        .border(1.dp, if (selected) style.selectedChipBg else style.border, style.chipShape)
                        .clickable(role = Role.Button) { model.selectPlaylistFilter(source) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        source.label,
                        style = style.chipStyle,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) style.selectedChipText else style.text,
                        maxLines = 1,
                    )
                }
            }
            Box(
                Modifier
                    .heightIn(min = 36.dp)
                    .clip(style.chipShape)
                    .background(style.raised)
                    .border(1.dp, style.border, style.chipShape)
                    .clickable(role = Role.Button) { createOpen = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(style.addIcon, contentDescription = null, tint = style.accent, modifier = Modifier.size(16.dp))
                    Text("New", style = style.chipStyle, fontWeight = FontWeight.SemiBold, color = style.text)
                }
            }
        }

        if (!state.loading && state.playlists.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (state.query.isNotBlank()) "No playlists match “${state.query}”."
                    else if (state.playlistFilter != PlaylistSource.All) "No ${state.playlistFilter.label.lowercase()} playlists yet."
                    else "No playlists yet. Tap New to create one.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = style.mutedText,
                )
            }
        } else if (useGrid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = style.horizontalPadding,
                    end = style.horizontalPadding,
                    top = 6.dp,
                    bottom = LocalBottomClearance.current + 12.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.playlists, key = { it.id }) { item ->
                    PlaylistGridCard(
                        item = item,
                        style = style,
                        onOpen = { openItem(item) },
                        onPlay = { playItem(item, shuffle = false) },
                        onShuffle = { playItem(item, shuffle = true) },
                        onPlayNext = { queueItem(item, next = true) },
                        onAddToQueue = { queueItem(item, next = false) },
                        onRename = { renameTarget = item },
                        onTogglePublic = { model.togglePlaylistPublic(item) },
                        onDuplicate = { model.duplicatePlaylist(item) },
                        onExportMix = { model.exportRadioMix(item) },
                        onDelete = { deleteTarget = item },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = LocalBottomClearance.current + 12.dp),
            ) {
                items(state.playlists, key = { it.id }) { item ->
                    PlaylistListRow(
                        item = item,
                        style = style,
                        onOpen = { openItem(item) },
                        onPlay = { playItem(item, shuffle = false) },
                        onShuffle = { playItem(item, shuffle = true) },
                        onPlayNext = { queueItem(item, next = true) },
                        onAddToQueue = { queueItem(item, next = false) },
                        onRename = { renameTarget = item },
                        onTogglePublic = { model.togglePlaylistPublic(item) },
                        onDuplicate = { model.duplicatePlaylist(item) },
                        onExportMix = { model.exportRadioMix(item) },
                        onDelete = { deleteTarget = item },
                    )
                }
            }
        }
    }

    if (createOpen) {
        var name by remember { mutableStateOf("") }
        val queueIds = remember { play.currentQueueSongIds() }
        AlertDialog(
            onDismissRequest = { createOpen = false },
            title = { Text("New playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(100) },
                        label = { Text("Playlist name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (queueIds.isNotEmpty()) {
                        Text(
                            "You can create an empty playlist or save the ${plural(queueIds.size, "track", "tracks")} currently in your queue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText,
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (queueIds.isNotEmpty()) {
                        TextButton(
                            enabled = name.isNotBlank(),
                            onClick = { createOpen = false; model.createPlaylist(name, queueIds) },
                        ) { Text("From queue") }
                    }
                    TextButton(
                        enabled = name.isNotBlank(),
                        onClick = { createOpen = false; model.createPlaylist(name) },
                    ) { Text("Create") }
                }
            },
            dismissButton = {
                TextButton(onClick = { createOpen = false }) { Text("Cancel") }
            },
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = { renameTarget = null; model.renamePlaylist(target, name) },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete “${target.title}”?") },
            text = {
                Text(
                    if (target.source == PlaylistSource.RadioMix)
                        "This removes the saved radio mix. The tracks in your library will not be deleted."
                    else
                        "This removes the playlist from Navidrome. The tracks in your library will not be deleted.",
                )
            },
            confirmButton = {
                TextButton(onClick = { deleteTarget = null; model.deletePlaylist(target) }) {
                    Text("Delete", color = style.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PlaylistListRow(
    item: LibraryPlaylistItem,
    style: PlaylistThemeStyle,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onRename: () -> Unit,
    onTogglePublic: () -> Unit,
    onDuplicate: () -> Unit,
    onExportMix: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = style.horizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaylistMosaicArt(item, style, Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = style.titleStyle, color = style.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Text(playlistMetaLine(item), style = style.metaStyle, color = style.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.source != PlaylistSource.Navidrome) {
                    SourcePill(item.source.label, style)
                }
            }
        }
        Box(
            Modifier
                .size(Target)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onPlay)
                .semantics { contentDescription = "Play ${item.title}" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(style.playIcon, contentDescription = null, tint = style.accent, modifier = Modifier.size(20.dp))
        }
        Box {
            Box(
                Modifier
                    .size(Target)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { menuOpen = true }
                    .semantics { contentDescription = "More options for ${item.title}" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(style.moreIcon, contentDescription = null, tint = style.mutedText, modifier = Modifier.size(20.dp))
            }
            PlaylistOverflowMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false },
                item = item,
                style = style,
                onOpen = onOpen,
                onShuffle = onShuffle,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onRename = onRename,
                onTogglePublic = onTogglePublic,
                onDuplicate = onDuplicate,
                onExportMix = onExportMix,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun PlaylistGridCard(
    item: LibraryPlaylistItem,
    style: PlaylistThemeStyle,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onRename: () -> Unit,
    onTogglePublic: () -> Unit,
    onDuplicate: () -> Unit,
    onExportMix: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(style.cardShape)
            .background(style.surface)
            .border(1.dp, style.border, style.cardShape)
            .clickable(role = Role.Button, onClick = onOpen),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            PlaylistMosaicArt(item, style, Modifier.fillMaxSize(), rounded = false)
            if (item.source != PlaylistSource.Navidrome) {
                Box(Modifier.align(Alignment.TopStart).padding(8.dp)) {
                    SourcePill(item.source.label, style, overlay = true)
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(role = Role.Button, onClick = onPlay)
                    .semantics { contentDescription = "Play ${item.title}" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(style.playIcon, contentDescription = null, tint = style.accent, modifier = Modifier.size(20.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.title, style = style.titleStyle, color = style.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(playlistMetaLine(item), style = style.metaStyle, color = style.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { menuOpen = true }
                        .semantics { contentDescription = "More options for ${item.title}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(style.moreIcon, contentDescription = null, tint = style.mutedText, modifier = Modifier.size(18.dp))
                }
                PlaylistOverflowMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    item = item,
                    style = style,
                    onOpen = onOpen,
                    onShuffle = onShuffle,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onRename = onRename,
                    onTogglePublic = onTogglePublic,
                    onDuplicate = onDuplicate,
                    onExportMix = onExportMix,
                    onDelete = onDelete,
                )
            }
        }
    }
}

@Composable
private fun PlaylistOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    item: LibraryPlaylistItem,
    style: PlaylistThemeStyle,
    onOpen: () -> Unit,
    onShuffle: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onRename: () -> Unit,
    onTogglePublic: () -> Unit,
    onDuplicate: () -> Unit,
    onExportMix: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Shuffle") }, onClick = { onDismiss(); onShuffle() })
        DropdownMenuItem(text = { Text("Play next") }, onClick = { onDismiss(); onPlayNext() })
        DropdownMenuItem(text = { Text("Add to queue") }, onClick = { onDismiss(); onAddToQueue() })
        if (item.source == PlaylistSource.Inbox) {
            DropdownMenuItem(text = { Text("Open & download missing") }, onClick = { onDismiss(); onOpen() })
        }
        if (item.source == PlaylistSource.RadioMix && item.navidromeId == null) {
            DropdownMenuItem(text = { Text("Export to Navidrome") }, onClick = { onDismiss(); onExportMix() })
        }
        if (item.canEditMetadata) {
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Rename") }, onClick = { onDismiss(); onRename() })
            DropdownMenuItem(
                text = { Text(if (item.isPublic) "Make private" else "Make public") },
                onClick = { onDismiss(); onTogglePublic() },
            )
        }
        DropdownMenuItem(text = { Text("Duplicate playlist") }, onClick = { onDismiss(); onDuplicate() })
        if (item.canDelete) {
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(if (item.source == PlaylistSource.RadioMix) "Remove saved mix…" else "Delete playlist…", color = style.danger) },
                onClick = { onDismiss(); onDelete() },
            )
        }
    }
}

@Composable
private fun SourcePill(label: String, style: PlaylistThemeStyle, overlay: Boolean = false) {
    Box(
        Modifier
            .clip(style.pillShape)
            .background(if (overlay) style.surface.copy(alpha = 0.88f) else style.raised)
            .border(1.dp, style.border, style.pillShape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            label,
            style = style.chipStyle,
            color = if (overlay) style.text else style.accentText,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlaylistMosaicArt(
    item: LibraryPlaylistItem,
    style: PlaylistThemeStyle,
    modifier: Modifier,
    rounded: Boolean = true,
) {
    val seed = item.id.hashCode()
    val palette = listOf(
        style.accent.copy(alpha = 0.35f),
        style.raised,
        style.accent.copy(alpha = 0.20f),
        style.border.copy(alpha = 0.65f),
    )
    fun pick(offset: Int) = palette[((seed ushr (offset * 3)) and 3)]
    val shape = if (rounded) style.artShape else RoundedCornerShape(0.dp)
    Column(modifier.clip(shape).background(style.raised)) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.weight(1f).fillMaxSize().background(pick(0)))
            Box(Modifier.weight(1f).fillMaxSize().background(pick(1)))
        }
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.weight(1f).fillMaxSize().background(pick(2)))
            Box(Modifier.weight(1f).fillMaxSize().background(pick(3)))
        }
    }
}

private fun playlistMetaLine(item: LibraryPlaylistItem): String {
    val songs = plural(item.trackCount, "track", "tracks")
    val dur = formatPlaylistDuration(item.durationSec)
    return when {
        item.missingCount != null && item.missingCount > 0 -> "$songs · ${item.missingCount} missing"
        dur.isNotEmpty() -> "$songs · $dur"
        else -> songs
    }
}
