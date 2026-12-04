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
import app.discair.model.RadioMixRequest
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
                        placeholder = { Text("e.g. jazz") }, singleLine = true,
                        supportingText = { Text("Use a genre, mood or style.") })
                }
            }
            item {
                if (artist) MixChoices("Familiarity", familiarity,
                    listOf("familiar" to "Familiar", "explore" to "Explore", "deep_cuts" to "Deep cuts", "lineage" to "Roots & Lineage"), !busy) { familiarity = it }
                else MixChoices("Mode", mode, listOf("easy" to "Easy", "medium" to "Medium", "hard" to "Hard"), !busy) { mode = it }
            }
            if (!artist) item {
                val shape = themeShape(16.dp)
                Row(Modifier.fillMaxWidth().clip(shape).background(p.raised).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(ArtIcons.Info, null, Modifier.size(20.dp), tint = p.textMuted)
                    Text("Preview your mix, play owned tracks and download discoveries.", color = p.textMuted,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            item { message?.let { Text(it, color = p.text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } }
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
                Text(if (busy) "Generating mix…" else if (artist) "Start Artist Radio" else "Generate mix")
                if (!busy) {
                    Spacer(Modifier.width(12.dp))
                    Icon(ArtIcons.Chevron, null, Modifier.size(20.dp))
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
            val stacked = maxWidth < 300.dp * LocalDensity.current.fontScale
            val choice: @Composable (Pair<String, String>, Modifier) -> Unit = { (value, title), modifier ->
                val on = value == selected
                Box(modifier.heightIn(min = 48.dp).clip(shape)
                    .background(if (on) fill else p.raised)
                    .then(if (on) Modifier.border(themeBorder(BorderStroke(1.dp, fill)), shape) else Modifier)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton, onClick = { choose(value) })
                    .padding(horizontal = 12.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Text(title, color = if (on) onFill else p.text, style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
            val group = Modifier.fillMaxWidth().selectableGroup().brutalShadow(shape).clip(shape)
                .background(p.raised).border(themeBorder(BorderStroke(1.dp, p.edge)), shape).padding(4.dp)
            if (stacked) Column(group, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { choice(it, Modifier.fillMaxWidth()) }
            } else Row(group, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { choice(it, Modifier.weight(1f)) }
            }
        }
    }
}
