package app.discair.ui.search

import app.discair.ui.common.ArtIcons
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import app.discair.ui.common.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.discair.model.SearchResult
import app.discair.ui.Opener
import app.discair.ui.common.Cover
import app.discair.ui.common.IndexListsRules
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OwnedMark
import app.discair.ui.common.PageHeading
import app.discair.ui.common.RowDivider
import app.discair.ui.common.Target
import app.discair.ui.common.routeKey
import app.discair.ui.theme.Ink

/** Where a search stands. Results stay in the order the server streamed them; nothing is re-ranked here. */
data class SearchState(
    val results: List<SearchResult> = emptyList(),
    val running: Boolean = false,
    val done: Boolean = false,
    val partial: Boolean = false,
    val sourceProblem: Boolean = false,
    val indexNotice: String? = null,
    val error: String? = null,
    val query: String = "",
) {
    val status: String?
        get() = when {
            error != null -> error
            query.isEmpty() -> null
            indexNotice != null && results.isEmpty() -> indexNotice
            running && results.isEmpty() -> "Searching…"
            running -> "Still searching…"
            indexNotice != null -> indexNotice
            sourceProblem || partial -> "Some sources did not answer, so this may be incomplete."
            done && results.isEmpty() -> "No matches."
            !done -> "Searching…"
            else -> null
        }
}

internal fun SearchResult.toQueueItem(absolute: (String) -> String): app.discair.player.QueueItem? {
    if (type != "song" || !owned || id.isBlank()) return null
    return app.discair.player.QueueItem(
        songId = id,
        title = name,
        artist = artist.orEmpty(),
        album = album.orEmpty(),
        albumId = albumId.orEmpty(),
        coverId = albumId.orEmpty(),
        coverUrl = artworkUrl?.takeIf { it.isNotBlank() }?.let(absolute).orEmpty(),
        durationSec = duration ?: 0,
        year = year,
        bitRateKbps = bitRate,
        suffix = suffix.orEmpty(),
        bitDepth = bitDepth,
        samplingRateHz = samplingRate,
        track = trackNumber,
    )
}

internal val typeOrder = listOf("artist" to "Artists", "album" to "Albums", "song" to "Tracks", "genre" to "Genres")

@Composable
fun SearchScreen(open: Opener, text: String, onText: (String) -> Unit) {
    val repo = LocalRepository.current
    val vm: SearchViewModel = viewModel(
        key = "search-${System.identityHashCode(repo)}",
        factory = SearchViewModelFactory(repo),
    )
    val observed by vm.state.collectAsState()
    val query = normalizeSearchQuery(text)
    val state = observed.takeIf { it.query == query } ?: SearchState(query = query)
    val focus = remember { FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    LaunchedEffect(vm, text) { vm.onQueryChange(text) }
    LaunchedEffect(Unit) { if (text.isEmpty()) focus.requestFocus() }

    val status = state.status
    val onSearchKey: () -> Unit = {
        keyboard?.hide()
        vm.submitNow(text)
    }

    // Soft Brut draws its own arrangement (CoverStackSearch.kt); every other theme continues below.
    if (app.discair.ui.common.isCoverStack() || app.discair.ui.common.isFlow() || app.discair.ui.common.isGallery() || app.discair.ui.common.isIndex() || app.discair.ui.common.isBento()) {
        if (app.discair.ui.common.isBento()) BentoSearch(text, onText, state, status, focus, onSearchKey, open)
        else if (app.discair.ui.common.isIndex()) IndexSearch(text, onText, state, status, focus, onSearchKey, open)
        else if (app.discair.ui.common.isGallery()) GallerySearch(text, onText, state, status, focus, onSearchKey, open)
        else if (app.discair.ui.common.isFlow()) FlowSearch(text, onText, state, status, focus, onSearchKey, open)
        else CoverStackSearch(text, onText, state, status, focus, onSearchKey, open)
        return
    }

    Column(Modifier.fillMaxSize()) {
        PageHeading("Search", Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp), large = true)
        OutlinedTextField(
            value = text, onValueChange = { onText(it.take(200)) }, singleLine = true,
            label = { Text("Artists, albums, tracks, genres") },
            leadingIcon = { Icon(ArtIcons.Search, contentDescription = null) },
            trailingIcon = {
                if (text.isNotEmpty()) IconButton(onClick = { onText("") }, Modifier.size(Target)) {
                    Icon(ArtIcons.Close, contentDescription = "Clear search")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchKey() }),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp).focusRequester(focus),
        )
        if (text.isBlank()) Text(
            "In your library first, then everything else.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        status?.let {
            Text(
                it, style = MaterialTheme.typography.bodyMedium,
                color = if (state.error != null) Ink.ChartRedText else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Results(state.results, open)
    }
}

@Composable
private fun Results(results: List<SearchResult>, open: Opener) {
    val grouped = remember(results) {
        val owned = results.filter { it.owned }
        val other = results.filter { !it.owned }.distinctBy { IndexListsRules.searchKey(it) }
        val ownedSections = typeOrder.mapNotNull { (type, title) ->
            val rows = owned.filter { it.type == type }.distinctBy { IndexListsRules.searchKey(it) }
            if (rows.isEmpty()) null else Triple(type, title, rows)
        }
        ownedSections to other
    }
    val (ownedSections, other) = grouped
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        ownedSections.forEach { (type, title, rows) ->
            item(key = "h-$type") { GroupHeading(title) }
            items(rows, key = { "o-" + IndexListsRules.searchKey(it) }) { ResultRow(it, open, Modifier.animateItem()) }
        }
        if (other.isNotEmpty()) {
            item(key = "h-other") { GroupHeading("Not in your library") }
            items(other, key = { "x-" + IndexListsRules.searchKey(it) }) { ResultRow(it, open, Modifier.animateItem(), showType = true) }
        }
    }
}

@Composable
private fun GroupHeading(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun ResultRow(r: SearchResult, open: Opener, modifier: Modifier = Modifier, showType: Boolean = false) {
    val repo = LocalRepository.current
    val ownedId = r.id.takeIf { r.owned }
    val detail = when (r.type) {
        "artist" -> listOfNotNull(r.albumCount?.let { if (it == 1) "1 album" else "$it albums" }, r.genre).joinToString(" · ")
        "album" -> listOfNotNull(r.artist, r.year?.toString()).joinToString(" · ")
        "song" -> listOfNotNull(r.artist, r.album).joinToString(" · ")
        else -> ""
    }
    val subtitle = listOfNotNull(
        if (showType) r.type.replaceFirstChar { it.uppercase() } else null,
        detail.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    val artist = r.artist
    val album = r.album
    val playActions = app.discair.ui.player.LocalPlayActions.current
    val ownedSong = r.toQueueItem(repo::absolute)
    val go: (() -> Unit)? = when {
        ownedSong != null -> { { playActions.playSong(ownedSong) } }
        r.type == "artist" -> { { open.artist(r.name, r.key, ownedId, r.mbid) } }
        r.type == "album" && artist != null -> { { open.album(r.key, artist, r.name, ownedId, r.year) } }
        // A song opens its album's page, which lists the track.
        r.type == "song" && artist != null && album != null -> { { open.album(routeKey(artist, album), artist, album, null, null) } }
        r.type == "genre" -> { { open.genre(r.tag ?: r.key, r.name) } }
        else -> null
    }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).let { if (go != null) it.clickable(role = Role.Button, onClick = go) else it }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (r.type != "genre") Cover(r.artworkUrl?.let(repo::absolute), Modifier.size(48.dp), circle = r.type == "artist")
            Column(Modifier.weight(1f)) {
                Text(r.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) Text(
                    subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (ownedSong != null) {
                IconButton(onClick = { playActions.queueSong(ownedSong, next = false) }, Modifier.size(Target)) {
                    Icon(app.discair.ui.player.PlayerIcons.QueueAdd, contentDescription = "Add ${r.name} to the queue")
                }
            } else if (r.type == "album" && !r.owned && artist != null) {
                // A missing album can be fetched from the result itself.
                app.discair.ui.common.GetAlbumButton(artist, r.name, app.discair.ui.common.pageMetadata(artist, r.name, r.year))
            } else if (r.type != "song" && r.owned) {
                // Owned is said in words; the icon only backs it up.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(ArtIcons.Check, contentDescription = null, tint = Ink.Ok, modifier = Modifier.size(18.dp))
                    Text("Owned", style = MaterialTheme.typography.labelLarge, color = Ink.Ok)
                }
            }
        }
        RowDivider()
    }
}
