package app.discair.ui.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.discair.data.AcquisitionHub
import app.discair.model.AcquisitionJob
import app.discair.model.TrackCandidate
import app.discair.model.TrackProgress
import app.discair.model.formatSpeed
import app.discair.ui.common.BentoButton
import app.discair.ui.common.BentoButtonKind
import app.discair.ui.common.BentoRules
import app.discair.ui.common.BentoTile
import app.discair.ui.common.BentoType
import app.discair.ui.common.GalleryTextLink
import app.discair.ui.common.IndexType
import app.discair.ui.common.LinearProgressIndicator
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.Target
import app.discair.ui.common.isBento
import app.discair.ui.common.isCoverStack
import app.discair.ui.common.isFlow
import app.discair.ui.common.isGallery
import app.discair.ui.common.isIndex
import app.discair.ui.discover.CoverStackLink
import app.discair.ui.theme.LocalPalette

/**
 * Global auto-switch bar (<100 KB/s for 10s), styled in each theme's own surface, typography, and colors.
 */
@Composable
fun AutoSwitchBar(hub: AcquisitionHub) {
    val palette = LocalPalette.current
    val label = "Auto-switch slow tracks (< 100 KB/s for 10s)"
    val content: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isIndex()) label.uppercase() else label,
                style = when {
                    isBento() -> BentoType.body()
                    isIndex() -> IndexType.label()
                    else -> MaterialTheme.typography.bodySmall
                },
                color = palette.text,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            )
            Switch(
                checked = hub.autoSwitchEnabled,
                onCheckedChange = { hub.setAutoSwitch(it) },
            )
        }
    }

    when {
        isBento() -> BentoTile(
            Modifier.fillMaxWidth().padding(horizontal = BentoRules.SIDE_MARGIN.dp, vertical = 4.dp),
        ) { content() }
        isIndex() -> Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            content()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        isGallery() -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
            content()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        isCoverStack() -> Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(10.dp),
            color = palette.surface,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) { content() }
        }
        else -> Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) { content() }
        }
    }
}

/**
 * Collapsible per-track list under a downloading album, inheriting each theme's buttons, fonts, and colors.
 */
@Composable
fun DownloadTrackListSection(
    job: AcquisitionJob,
    hub: AcquisitionHub,
    onSwapTrack: (TrackProgress) -> Unit,
) {
    val tracks = job.progress?.tracks.orEmpty()
    if (!job.status.equals("downloading", ignoreCase = true) || tracks.isEmpty()) return

    var expanded by remember(job.key) { mutableStateOf(false) }
    val palette = LocalPalette.current
    val doneCount = tracks.count { it.state == "done" }
    val issueCount = tracks.count { it.state in setOf("slow", "queued", "failed") }
    val toggleLabel = if (expanded) {
        "Hide tracks ($doneCount/${tracks.size})"
    } else if (issueCount > 0) {
        "Show tracks ($doneCount/${tracks.size} · $issueCount stalled)"
    } else {
        "Show tracks ($doneCount/${tracks.size})"
    }

    val horizontalPad = when {
        isBento() -> BentoRules.SIDE_MARGIN.dp
        isGallery() -> 20.dp
        else -> 16.dp
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = horizontalPad, vertical = 4.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Target)
                .clickable(role = Role.Button, onClickLabel = toggleLabel) { expanded = !expanded }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = (if (expanded) "▾ " else "▸ ") + (if (isIndex()) toggleLabel.uppercase() else toggleLabel),
                style = when {
                    isBento() -> BentoType.body()
                    isIndex() -> IndexType.label()
                    else -> MaterialTheme.typography.labelLarge
                },
                color = if (issueCount > 0) palette.accent else palette.textMuted,
            )
        }

        if (expanded) {
            val rows: @Composable () -> Unit = {
                Column(Modifier.fillMaxWidth()) {
                    tracks.forEachIndexed { idx, track ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ThemedTrackRow(
                            track = track,
                            onSwap = { onSwapTrack(track) },
                            onRetry = { hub.retryTrack(job, track.id) },
                            onSkip = { hub.skipTrack(job, track.id) },
                        )
                    }
                }
            }
            when {
                isBento() -> BentoTile(Modifier.fillMaxWidth()) { rows() }
                isCoverStack() -> Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surface,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                ) { Column(Modifier.padding(10.dp)) { rows() } }
                isFlow() -> Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface,
                ) { Column(Modifier.padding(10.dp)) { rows() } }
                else -> Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) { rows() }
            }
        }
    }
}

@Composable
private fun ThemedTrackRow(
    track: TrackProgress,
    onSwap: () -> Unit,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
) {
    val palette = LocalPalette.current
    val titleStyle = when {
        isBento() -> BentoType.body()
        isIndex() -> IndexType.label()
        else -> MaterialTheme.typography.bodyMedium
    }
    val metaStyle = when {
        isBento() -> BentoType.body()
        isIndex() -> IndexType.label()
        else -> MaterialTheme.typography.bodySmall
    }
    val stateText = when (track.state) {
        "done" -> "Done"
        "slow" -> track.autoSwitchInSeconds?.let { "Slow · Auto-switch in ${it}s" } ?: "Slow"
        "queued" -> "Queued"
        "failed" -> "Failed"
        "skipped" -> "Skipped"
        else -> "Downloading"
    }
    val stateColor: Color = when (track.state) {
        "done" -> palette.accent
        "slow", "queued" -> palette.accent
        "failed" -> MaterialTheme.colorScheme.error
        else -> palette.textMuted
    }
    val speedText = if (track.state == "done") "100%" else formatSpeed(track.speedBytesPerSecond)

    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            val prefix = if (track.trackNumber.isNotBlank()) "${track.trackNumber} " else ""
            Text(
                text = "$prefix${track.title}",
                style = titleStyle,
                fontWeight = FontWeight.Medium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(speedText, style = metaStyle, color = if (track.state == "slow") palette.accent else palette.textMuted)
        }

        LinearProgressIndicator(
            progress = { (track.percent / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stateText, style = metaStyle, color = stateColor)
            if (track.altPeer && track.peer.isNotBlank()) {
                Text("peer: ${track.peer}", style = metaStyle, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (track.state != "done" && track.state != "skipped") {
            ThemedTrackActions(
                showRetry = track.state == "failed",
                onSwap = onSwap,
                onRetry = onRetry,
                onSkip = onSkip,
            )
        }
    }
}

@Composable
private fun ThemedTrackActions(
    showRetry: Boolean,
    onSwap: () -> Unit,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            isBento() -> {
                BentoButton("Swap Source", onClick = onSwap, kind = BentoButtonKind.Outline, small = true)
                if (showRetry) BentoButton("Retry", onClick = onRetry, kind = BentoButtonKind.Outline, small = true)
                BentoButton("Skip", onClick = onSkip, kind = BentoButtonKind.Outline, small = true)
            }
            isIndex() -> {
                Text(
                    "SWAP SOURCE →",
                    style = IndexType.label(),
                    color = palette.accent,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onSwap).padding(vertical = 6.dp),
                )
                if (showRetry) {
                    Text(
                        "RETRY →",
                        style = IndexType.label(),
                        color = palette.text,
                        modifier = Modifier.clickable(role = Role.Button, onClick = onRetry).padding(vertical = 6.dp),
                    )
                }
                Text(
                    "SKIP",
                    style = IndexType.label(),
                    color = palette.textMuted,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onSkip).padding(vertical = 6.dp),
                )
            }
            isGallery() -> {
                GalleryTextLink("Swap source", onClick = onSwap)
                if (showRetry) GalleryTextLink("Retry", onClick = onRetry)
                GalleryTextLink("Skip", onClick = onSkip)
            }
            isCoverStack() -> {
                CoverStackLink("Swap source", onClick = onSwap)
                if (showRetry) CoverStackLink("Retry", onClick = onRetry)
                CoverStackLink("Skip", onClick = onSkip)
            }
            else -> {
                OutlinedButton(onClick = onSwap) { Text("Swap Source") }
                if (showRetry) OutlinedButton(onClick = onRetry) { Text("Retry") }
                OutlinedButton(onClick = onSkip) { Text("Skip") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwapTrackSourceSheet(
    job: AcquisitionJob,
    track: TrackProgress,
    hub: AcquisitionHub,
    onDismiss: () -> Unit,
) {
    var candidates by remember(job.key, track.id) { mutableStateOf<List<TrackCandidate>?>(null) }
    LaunchedEffect(job.key, track.id) {
        candidates = hub.trackCandidates(job, track.id)
    }
    val palette = LocalPalette.current

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Swap source for \"${track.title}\"",
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            Text(
                "Cancels this track on ${track.peer} and downloads it from another peer. Other tracks keep going.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
            )
            OutlinedButton(
                onClick = {
                    onDismiss()
                    hub.swapTrackSource(job, track.id, candidate = null)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Auto-pick best available peer")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val list = candidates
            when {
                list == null -> Text("Loading alternate peers…", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                list.isEmpty() -> Text("No alternate peers cached for this track yet.", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                else -> list.forEach { cand ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                hub.swapTrackSource(job, track.id, candidate = cand)
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(cand.username, style = MaterialTheme.typography.bodyMedium, color = palette.text)
                            Text(
                                "${if (cand.hasFreeUploadSlot) "Free slot" else "Busy"} · Queue: ${cand.queueLength}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                            )
                        }
                        Text(formatSpeed(cand.uploadSpeed.toDouble()), style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
