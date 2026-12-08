package app.discair.ui.discover

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import app.discair.model.PinRadioMixRequest
import app.discair.model.RadioMixRequest
import app.discair.model.SavedRadioMix
import app.discair.ui.common.OutlinedButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.discair.net.classifyException
import app.discair.player.QueueItem
import app.discair.ui.LocalBottomClearance
import app.discair.ui.common.ArtIcons
import app.discair.ui.common.BackBar
import app.discair.ui.common.BentoIcons
import app.discair.ui.common.BentoRow
import app.discair.ui.common.BentoTile
import app.discair.ui.common.BentoTileHeader
import app.discair.ui.common.BentoTone
import app.discair.ui.common.Button
import app.discair.ui.common.CoverStackDivider
import app.discair.ui.common.CoverStackHeading
import app.discair.ui.common.FlowDivider
import app.discair.ui.common.FlowHeading
import app.discair.ui.common.GalleryIcons
import app.discair.ui.common.GalleryRow
import app.discair.ui.common.GalleryRules
import app.discair.ui.common.GallerySectionHead
import app.discair.ui.common.Heading
import app.discair.ui.common.IndexIcons
import app.discair.ui.common.IndexRow
import app.discair.ui.common.IndexRules
import app.discair.ui.common.IndexSectionHead
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OutlinedTextField
import app.discair.ui.common.RowDivider
import app.discair.ui.theme.Layout
import app.discair.ui.theme.LocalPalette
import app.discair.ui.theme.brutalShadow
import app.discair.ui.theme.themeBorder
import app.discair.ui.theme.themeShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val LocalOpenRadioMix = compositionLocalOf<(String, String?) -> Unit> { { _, _ -> } }

/** Shared compact entry; stacks at large font sizes instead of truncating the action. */
@Composable
internal fun RadioMixEntry(modifier: Modifier = Modifier) {
    val open = LocalOpenRadioMix.current
    val p = LocalPalette.current
    val gutter = when (p.layout) {
        Layout.Gallery -> GalleryRules.GUTTER.dp
        Layout.Index -> IndexRules.GUTTER.dp
        Layout.Bento -> 12.dp
        else -> 16.dp
    }
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 8.dp)) {
        val stacked = maxWidth < 300.dp * LocalDensity.current.fontScale
        val action: @Composable () -> Unit = {
            Button(onClick = { open("discovery", null) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(if (p.layout == Layout.Bento) BentoIcons.Spark else IndexIcons.Spark, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Make a mix")
            }
        }
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Find your next favourite", color = p.textMuted, style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.align(Alignment.End)) { action() }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Find your next favourite", Modifier.weight(1f), color = p.textMuted, style = MaterialTheme.typography.bodyMedium)
                action()
            }
        }
    }
}

private const val RADIO_TITLE = "Start artist radio"
private const val RADIO_SUB = "Owned tracks from this artist and similar"
private const val DISCOVERY_TITLE = "Discovery mix"
private const val DISCOVERY_SUB = "Browse, play owned, and download new tracks"

@Composable
internal fun ArtistRadioActions(mbid: String?) {
    if (mbid.isNullOrBlank()) return
    val open = LocalOpenRadioMix.current
    val onRadio = { open("artist", mbid) }
    val onDiscovery = { open("discovery", mbid) }
    when (LocalPalette.current.layout) {
        Layout.Index -> IndexArtistMixes(onRadio, onDiscovery)
        Layout.Bento -> BentoArtistMixes(onRadio, onDiscovery)
        Layout.Gallery -> GalleryArtistMixes(onRadio, onDiscovery)
        Layout.Flow -> FlowArtistMixes(onRadio, onDiscovery)
        Layout.CoverStack -> CoverStackArtistMixes(onRadio, onDiscovery)
        else -> StandardArtistMixes(onRadio, onDiscovery)
    }
}

@Composable
private fun MixIconBadge(icon: ImageVector, radius: Dp, tint: Color, bg: Color, border: Color?, size: Dp = 36.dp) {
    val shape = RoundedCornerShape(radius)
    Box(
        Modifier.size(size).clip(shape).background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = tint)
    }
}

@Composable
private fun IndexArtistMixes(onRadio: () -> Unit, onDiscovery: () -> Unit) {
    val p = LocalPalette.current
    val gutter = IndexRules.GUTTER.dp
    Column(Modifier.fillMaxWidth()) {
        IndexSectionHead("Mixes", meta = "2")
        IndexRow(
            RADIO_TITLE, Modifier.padding(horizontal = gutter), meta = RADIO_SUB, onClick = onRadio, divider = true,
            lead = { MixIconBadge(IndexIcons.Radio, IndexRules.BUTTON_RADIUS.dp, p.accent, p.surface, p.edge) },
            trail = { Icon(IndexIcons.Chevron, null, Modifier.size(IndexRules.ICON_INLINE.dp), tint = p.textMuted) },
        )
        IndexRow(
            DISCOVERY_TITLE, Modifier.padding(horizontal = gutter), meta = DISCOVERY_SUB, onClick = onDiscovery, divider = false,
            lead = { MixIconBadge(IndexIcons.Disc, IndexRules.BUTTON_RADIUS.dp, p.accent, p.surface, p.edge) },
            trail = { Icon(IndexIcons.Chevron, null, Modifier.size(IndexRules.ICON_INLINE.dp), tint = p.textMuted) },
        )
    }
}

@Composable
private fun BentoArtistMixes(onRadio: () -> Unit, onDiscovery: () -> Unit) {
    val p = LocalPalette.current
    BentoTile(Modifier.padding(horizontal = 12.dp).fillMaxWidth(), tone = BentoTone.Surface) {
        BentoTileHeader("Mixes")
        Spacer(Modifier.height(6.dp))
        BentoRow(
            title = RADIO_TITLE, subtitle = RADIO_SUB, showDivider = true, onClick = onRadio,
            lead = { MixIconBadge(BentoIcons.Radio, 10.dp, p.control, p.raised, null, size = 40.dp) },
            trail = { Icon(BentoIcons.Chevron, null, Modifier.size(18.dp), tint = p.textMuted) },
        )
        BentoRow(
            title = DISCOVERY_TITLE, subtitle = DISCOVERY_SUB, showDivider = false, onClick = onDiscovery,
            lead = { MixIconBadge(BentoIcons.Disc, 10.dp, p.control, p.raised, null, size = 40.dp) },
            trail = { Icon(BentoIcons.Chevron, null, Modifier.size(18.dp), tint = p.textMuted) },
        )
    }
}

@Composable
private fun GalleryArtistMixes(onRadio: () -> Unit, onDiscovery: () -> Unit) {
    val p = LocalPalette.current
    val gutter = GalleryRules.GUTTER.dp
    Column(Modifier.fillMaxWidth()) {
        GallerySectionHead("Mixes")
        GalleryRow(
            RADIO_TITLE, Modifier.padding(horizontal = gutter), sub = RADIO_SUB, onClick = onRadio, divider = true,
            lead = { MixIconBadge(GalleryIcons.Radio, 2.dp, p.control, p.mat, p.edge, size = 40.dp) },
            trail = { Icon(GalleryIcons.Chevron, null, Modifier.size(18.dp), tint = p.textMuted) },
        )
        GalleryRow(
            DISCOVERY_TITLE, Modifier.padding(horizontal = gutter), sub = DISCOVERY_SUB, onClick = onDiscovery, divider = false,
            lead = { MixIconBadge(GalleryIcons.Disc, 2.dp, p.control, p.mat, p.edge, size = 40.dp) },
            trail = { Icon(GalleryIcons.Chevron, null, Modifier.size(18.dp), tint = p.textMuted) },
        )
    }
}

@Composable
private fun FlowArtistMixes(onRadio: () -> Unit, onDiscovery: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        FlowHeading("Mixes", Modifier.padding(top = 20.dp, bottom = 6.dp))
        PlainMixRow(RADIO_TITLE, RADIO_SUB, ArtIcons.Radio, 8.dp, p.accent, p.surface, p.edge, onRadio)
        FlowDivider(Modifier.padding(horizontal = 16.dp))
        PlainMixRow(DISCOVERY_TITLE, DISCOVERY_SUB, ArtIcons.Disc, 8.dp, p.accent, p.surface, p.edge, onDiscovery)
    }
}

@Composable
private fun CoverStackArtistMixes(onRadio: () -> Unit, onDiscovery: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        CoverStackHeading("Mixes", Modifier.padding(top = 16.dp, bottom = 6.dp))
        PlainMixRow(RADIO_TITLE, RADIO_SUB, ArtIcons.Radio, 6.dp, p.accent, p.surface, p.edge, onRadio)
        CoverStackDivider(Modifier.padding(horizontal = 16.dp))
        PlainMixRow(DISCOVERY_TITLE, DISCOVERY_SUB, ArtIcons.Disc, 6.dp, p.accent, p.surface, p.edge, onDiscovery)
    }
}

@Composable
private fun StandardArtistMixes(onRadio: () -> Unit, onDiscovery: () -> Unit) {
    val p = LocalPalette.current
    val radius = (p.shape?.radius ?: 8f).dp
    Column(Modifier.fillMaxWidth()) {
        Heading("Mixes", Modifier.padding(horizontal = 16.dp))
        PlainMixRow(RADIO_TITLE, RADIO_SUB, ArtIcons.Radio, radius, p.accent, p.raised, p.edge, onRadio)
        RowDivider(Modifier.padding(horizontal = 16.dp))
        PlainMixRow(DISCOVERY_TITLE, DISCOVERY_SUB, ArtIcons.Disc, radius, p.accent, p.raised, p.edge, onDiscovery)
    }
}

@Composable
private fun PlainMixRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    radius: Dp,
    accent: Color,
    badgeBg: Color,
    badgeBorder: Color,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $subtitle" }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MixIconBadge(icon, radius, accent, badgeBg, badgeBorder, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
            Text(subtitle, color = p.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        }
        Icon(ArtIcons.Chevron, null, Modifier.size(18.dp), tint = p.textMuted)
    }
}

@Composable
internal fun RadioMixScreen(kind: String, artistMbid: String?, onBack: () -> Unit, onPlay: (List<QueueItem>) -> Unit) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    var tag by rememberSaveable(kind, artistMbid) { mutableStateOf("") }
    var familiarity by rememberSaveable(kind, artistMbid) { mutableStateOf("familiar") }
    var mode by rememberSaveable(kind, artistMbid) { mutableStateOf("easy") }
    var previewId by rememberSaveable(kind, artistMbid) { mutableStateOf<String?>(null) }
    // In-flight work belongs to this composition; restored screens never replay an old request.
    var busy by androidx.compose.runtime.remember(repo, kind, artistMbid) { mutableStateOf(false) }
    var message by rememberSaveable(kind, artistMbid) { mutableStateOf<String?>(null) }
    var savedMixes by androidx.compose.runtime.remember(repo) { mutableStateOf<List<SavedRadioMix>>(emptyList()) }
    var savedLoading by androidx.compose.runtime.remember(repo) { mutableStateOf(false) }
    var savedError by androidx.compose.runtime.remember(repo) { mutableStateOf<String?>(null) }
    var savedTick by androidx.compose.runtime.remember(repo) { mutableIntStateOf(0) }
    val showSavedSection = kind != "artist" && artistMbid == null
    LaunchedEffect(repo, showSavedSection, previewId, savedTick) {
        if (!showSavedSection || previewId != null) return@LaunchedEffect
        savedLoading = true
        savedError = null
        try {
            savedMixes = withContext(Dispatchers.IO) { repo.savedRadioMixes().items }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            savedError = classifyException(e, networkAvailable = true).message
        } finally {
            savedLoading = false
        }
    }
    val currentId = previewId
    if (currentId != null) {
        androidx.activity.compose.BackHandler { previewId = null }
        RadioMixDetailScreen(currentId, onBack = { previewId = null }, onPlay = onPlay)
        return
    }
    val artist = kind == "artist"
    val p = LocalPalette.current
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val bottomClearance = if (keyboardOpen) 0.dp else LocalBottomClearance.current
    Column(Modifier.fillMaxSize().background(p.ink).statusBarsPadding().imePadding()) {
        BackBar(onBack, if (artist) "Artist Radio" else "Discover")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (artist) "Artist Radio" else "Make a mix", color = p.text,
                        style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                    Text(if (artist) "Play a mix of owned tracks from this artist and similar artists."
                        else if (artistMbid != null) "Find something new from this artist."
                        else "Pick a tag. Find something new.", color = p.textMuted)
                }
            }
            if (artistMbid == null) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tag", color = p.text, style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() })
                    OutlinedTextField(tag, { tag = it }, modifier = Modifier.fillMaxWidth()
                        .semantics { contentDescription = "Tag" }, enabled = !busy,
                        placeholder = { Text("Search a genre, mood or style") }, singleLine = true)
                    TagChips(tag, enabled = !busy) { tag = it }
                }
            }
            item {
                if (artist) MixChoices("Familiarity", familiarity,
                    listOf("familiar" to "Familiar", "explore" to "Explore", "deep_cuts" to "Deep cuts", "lineage" to "Roots & Lineage"), !busy) { familiarity = it }
                else ModeCards(mode, !busy) { mode = it }
            }
            if (!artist) item {
                Text("Preview your mix, play owned tracks and download discoveries.", color = p.textMuted,
                    style = MaterialTheme.typography.bodySmall)
            }
            item { message?.let { Text(it, color = p.text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } }
            if (showSavedSection) item {
                SavedMixesSection(
                    items = savedMixes,
                    loading = savedLoading,
                    error = savedError,
                    onRefresh = { savedTick++ },
                    onOpen = { previewId = it },
                    onRemove = { id ->
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { repo.unpinRadioMix(id) }
                                savedMixes = savedMixes.filterNot { it.previewId == id }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                savedError = classifyException(e, networkAvailable = true).message
                            }
                        }
                    },
                )
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp,
            bottom = 16.dp + bottomClearance)) {
            Button(onClick = {
                if (!busy) {
                    busy = true
                    message = null
                    scope.launch {
                        try {
                            val mix = app.discair.data.generateRadioMix(
                                RadioMixRequest(kind, artistMbid, tag.trim().takeIf { artistMbid == null }, familiarity, mode),
                                repo::previewRadioMix, onPlay,
                            )
                            val id = mix.previewId
                            if (mix.state == "ready" && id != null) {
                                val title = RadioMixRules.savedMixTitle(
                                    kind = kind,
                                    tag = tag.takeIf { artistMbid == null },
                                    serverTitle = mix.title,
                                )
                                withContext(Dispatchers.IO) {
                                    runCatching { repo.pinRadioMix(id, PinRadioMixRequest(title = title, autoExport = true)) }
                                }
                                previewId = id
                            } else message = mix.explanation
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            message = classifyException(e, networkAvailable = true).message
                        } finally { busy = false }
                    }
                }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                enabled = !busy && (artistMbid != null || tag.trim().length in 1..80)) {
                Text(RadioMixRules.generateLabel(busy, artist, tag.takeIf { artistMbid == null }))
                if (!busy) {
                    Spacer(Modifier.width(12.dp))
                    Icon(ArtIcons.Chevron, null, Modifier.size(20.dp))
                }
            }
        }
    }
}

/** The words for the Make a mix page; no domain rules, only what the screen says. */
internal object RadioMixRules {
    /** Starting points under the tag field; a tap fills the field. The server still decides what the tag finds. */
    val suggestedTags = listOf("jazz", "afrobeat", "ambient", "cumbia", "krautrock", "soul", "house", "folk")

    /** The three modes, each with what it does in plain words and how many of three bars it fills. */
    data class Mode(val value: String, val title: String, val description: String, val level: Int)
    val modes = listOf(
        Mode("easy", "Easy", "Close matches and well-known tracks", 1),
        Mode("medium", "Medium", "A wider mix with some deeper cuts", 2),
        Mode("hard", "Hard", "Far-reaching and obscure", 3),
    )

    /** "Generate jazz mix" once a tag is typed; "Generate mix" without one; "Generating mix…" while busy. */
    fun generateLabel(busy: Boolean, artist: Boolean, tag: String?): String {
        val t = tag?.trim().orEmpty()
        return when {
            busy -> "Generating mix…"
            artist -> "Start Artist Radio"
            t.isNotEmpty() && t.length <= 24 -> "Generate $t mix"
            else -> "Generate mix"
        }
    }

    private val mixDateFormatter: java.time.format.DateTimeFormatter =
        java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.US)

    /** Names a saved mix from its seed genre/tag or artist/server title plus a date. */
    fun savedMixTitle(
        kind: String,
        tag: String?,
        serverTitle: String?,
        date: java.time.LocalDate = java.time.LocalDate.now(),
    ): String {
        val formattedDate = date.format(mixDateFormatter)
        val cleanTag = tag?.trim().orEmpty()
        val base = when {
            cleanTag.isNotEmpty() -> {
                val titled = cleanTag.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.US) else it.toString() }
                "$titled Mix"
            }
            !serverTitle.isNullOrBlank() -> serverTitle.trim()
            kind == "artist" -> "Artist Radio"
            else -> "Discovery Mix"
        }
        return if (base.endsWith(formattedDate)) base else "$base · $formattedDate"
    }
}

/** Tappable tag suggestions; the one matching the field is filled. Wraps onto more lines as needed. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TagChips(tag: String, enabled: Boolean, choose: (String) -> Unit) {
    val p = LocalPalette.current
    val shape = themeShape(if (p.layout == Layout.Index || p.layout == Layout.Gallery) 2.dp else 12.dp)
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(top = 4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioMixRules.suggestedTags.forEach { t ->
            val on = tag.trim().equals(t, ignoreCase = true)
            Box(
                Modifier.heightIn(min = 40.dp).clip(shape).background(if (on) p.accent else Color.Transparent)
                    .border(1.dp, if (on) p.accent else p.edge, shape)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton) { choose(t) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t, color = if (on) p.onAccent else p.text, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

/** "How adventurous?": one outlined card per mode with its description and filled bars; the chosen one is outlined in the accent. */
@Composable
private fun ModeCards(selected: String, enabled: Boolean, choose: (String) -> Unit) {
    val p = LocalPalette.current
    val shape = themeShape(if (p.layout == Layout.Index || p.layout == Layout.Gallery) 2.dp else 12.dp)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("How adventurous?", color = p.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        RadioMixRules.modes.forEach { m ->
            val on = m.value == selected
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(if (on) p.accentDim else Color.Transparent)
                    .border(if (on) 1.5.dp else 1.dp, if (on) p.accent else p.edge, shape)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton) { choose(m.value) }
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(m.title, color = p.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(m.description, color = p.textMuted, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) { i -> Box(Modifier.size(width = 6.dp, height = 14.dp).background(if (i < m.level) p.accent else p.edge)) }
                }
            }
        }
    }
}

@Composable
private fun MixChoices(label: String, selected: String, options: List<Pair<String, String>>, enabled: Boolean, choose: (String) -> Unit) {
    val p = LocalPalette.current
    val controlPalette = p.layout in listOf(Layout.Gallery, Layout.Index, Layout.Bento)
    val fill = if (controlPalette) p.control else p.accent
    val onFill = if (controlPalette) p.onControl else p.onAccent
    val radius = when (p.layout) {
        Layout.Gallery -> 2.dp
        Layout.Index -> 4.dp
        Layout.Flow -> 12.dp
        else -> 16.dp
    }
    val shape = themeShape(radius)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, color = p.text, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() })
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val stacked = maxWidth < 300.dp * fontScale
            val twoByTwo = !stacked && options.size == 4 && maxWidth < 520.dp * fontScale
            val choice: @Composable (Pair<String, String>, Modifier) -> Unit = { (value, title), modifier ->
                val on = value == selected
                Box(modifier.heightIn(min = 48.dp).clip(shape)
                    .background(if (on) fill else p.raised)
                    .then(if (on) Modifier.border(themeBorder(BorderStroke(1.dp, fill)), shape) else Modifier)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton, onClick = { choose(value) })
                    .padding(horizontal = 10.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        title,
                        color = if (on) onFill else p.text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val group = Modifier.fillMaxWidth().selectableGroup().brutalShadow(shape).clip(shape)
                .background(p.raised).border(themeBorder(BorderStroke(1.dp, p.edge)), shape).padding(4.dp)
            when {
                stacked -> Column(group, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { choice(it, Modifier.fillMaxWidth()) }
                }
                twoByTwo -> Column(group, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.chunked(2).forEach { rowOptions ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            rowOptions.forEach { choice(it, Modifier.weight(1f)) }
                        }
                    }
                }
                else -> Row(group, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { choice(it, Modifier.weight(1f)) }
                }
            }
        }
    }
}


@Composable
private fun SavedMixesSection(
    items: List<SavedRadioMix>,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val p = LocalPalette.current
    val shape = themeShape(if (p.layout == Layout.Index || p.layout == Layout.Gallery) 2.dp else 12.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Saved Mixes",
                color = p.text,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            OutlinedButton(onClick = onRefresh, enabled = !loading) {
                Text(if (loading) "Refreshing…" else "Refresh")
            }
        }
        if (error != null && items.isEmpty()) {
            Text(error, color = p.textMuted, style = MaterialTheme.typography.bodySmall)
        } else if (items.isEmpty() && !loading) {
            Text(
                "Save a generated mix to track downloads and export it to Navidrome once ready.",
                color = p.textMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            items.forEach { item ->
                Row(
                    Modifier.fillMaxWidth()
                        .clip(shape)
                        .background(p.surface)
                        .border(1.dp, p.edge, shape)
                        .clickable(role = Role.Button) { onOpen(item.previewId) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            item.title,
                            color = p.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            item.statusLabel,
                            color = p.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    OutlinedButton(onClick = { onRemove(item.previewId) }) {
                        Text("Remove")
                    }
                }
            }
        }
    }
}
