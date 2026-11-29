package app.discair.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import app.discair.ui.common.FilterChip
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
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.OutlinedTextField
import app.discair.ui.common.PageHeading
import app.discair.ui.common.RowDivider
import app.discair.ui.theme.Layout
import app.discair.ui.theme.LocalPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val LocalOpenRadioMix = compositionLocalOf<(String, String?) -> Unit> { { _, _ -> } }

@Composable
internal fun RadioMixEntry() {
    val open = LocalOpenRadioMix.current
    OutlinedButton(onClick = { open("discovery", null) },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().heightIn(min = 48.dp)) {
        Text("Discover a mix")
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
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(onBack, if (artist) "Artist Radio" else "Discovery Mix")
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp,
            bottom = 24.dp + LocalBottomClearance.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { PageHeading(if (artist) "Artist Radio" else "Discover a mix", large = true) }
            item { Text(if (artist) "Play a mix of owned tracks from this artist and similar artists."
                else "Browse a mix, play owned tracks, and download discoveries.") }
            if (artistMbid == null) item {
                OutlinedTextField(tag, { tag = it }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                    label = { Text("Tag") }, placeholder = { Text("e.g. jazz") }, singleLine = true,
                    supportingText = { Text("For an artist seed, open Discover a mix on an artist page.") })
            }
            item {
                if (artist) MixChoices("Familiarity", familiarity,
                    listOf("familiar" to "Familiar", "explore" to "Explore", "deep_cuts" to "Deep cuts"), !busy) { familiarity = it }
                else MixChoices("Mode", mode, listOf("easy" to "Easy", "medium" to "Medium", "hard" to "Hard"), !busy) { mode = it }
            }
            item {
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
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !busy && (artistMbid != null || tag.trim().length in 1..80)) {
                    Text(if (busy) "Generating mix…" else if (artist) "Start Artist Radio" else "Generate mix")
                }
            }
            item { message?.let { Text(it, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } }
        }
    }
}

@Composable
private fun MixChoices(label: String, selected: String, options: List<Pair<String, String>>, enabled: Boolean, choose: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options, key = { it.first }) { (value, title) ->
                FilterChip(selected = selected == value, onClick = { choose(value) }, enabled = enabled,
                    label = { Text(title) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
    }
}
