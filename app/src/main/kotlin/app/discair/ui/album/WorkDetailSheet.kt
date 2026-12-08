package app.discair.ui.album

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.discair.model.ArtistEditionHelpers
import app.discair.model.MaqamInfo
import app.discair.model.MaqamJins
import app.discair.model.MusicWork
import app.discair.model.WorkPage
import app.discair.model.WorkPoem
import app.discair.model.WorkSummary
import app.discair.ui.common.Load
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.rememberLoad
import app.discair.ui.theme.Ink

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkDetailSheet(
    work: MusicWork,
    onDismiss: () -> Unit,
) {
    val repo = LocalRepository.current
    val uri = LocalUriHandler.current
    val loaded = rememberLoad(work.mbid) { repo.workPage(work.mbid) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val page = (loaded.state as? Load.Ready)?.value
            val title = page?.work?.canonicalName?.takeIf { it.isNotBlank() }
                ?: work.title?.takeIf { it.isNotBlank() }
                ?: work.mbid

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                    ArtistEditionHelpers.formatWorkCredits(work)?.let { credits ->
                        Text(
                            credits,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                work.sourceUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    Text(
                        "MusicBrainz",
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink.AccentText,
                        modifier = Modifier
                            .padding(start = 12.dp, top = 4.dp)
                            .clickable(role = Role.Button) { uri.openUri(url) },
                    )
                }
            }

            when (val state = loaded.state) {
                Load.Loading -> {
                    Text(
                        "Loading work details…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is Load.Failed -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Could not load work details.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = loaded.reload) {
                            Text("Try again")
                        }
                    }
                }
                is Load.Ready -> {
                    WorkPageBody(state.value)
                }
            }
        }
    }
}

@Composable
private fun WorkPageBody(page: WorkPage) {
    if (page.summary.recordings > 0) {
        Text(
            formatWorkSummary(page.summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    page.maqamInfo?.let { maqam ->
        MaqamKnowledgeCard(maqam)
    }

    page.poem?.takeIf { it.excerpt.isNotBlank() || it.title.isNotBlank() }?.let { poem ->
        WorkPoemCard(poem)
    }

    if (page.writtenBy.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Written by",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            page.writtenBy.forEach { contributor ->
                val roles = contributor.relations.mapNotNull { it.role?.trim()?.takeIf(String::isNotEmpty) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        contributor.entity.canonicalName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (roles.isNotEmpty()) {
                        Text(
                            roles.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (page.versions.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Recorded versions",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            page.versions.take(12).forEach { version ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        version.recording.canonicalName,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (version.owned) {
                        Text(
                            "In library",
                            style = MaterialTheme.typography.labelSmall,
                            color = Ink.AccentText,
                        )
                    }
                    if (version.attributes.isNotEmpty()) {
                        Text(
                            version.attributes.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MaqamKnowledgeCard(maqam: MaqamInfo) {
    val uri = LocalUriHandler.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    maqam.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                maqam.nameAr?.takeIf { it.isNotBlank() }?.let { ar ->
                    Text(
                        ar,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            maqam.url?.takeIf { it.isNotBlank() }?.let { url ->
                Text(
                    "DiArMaqAr",
                    style = MaterialTheme.typography.labelMedium,
                    color = Ink.AccentText,
                    modifier = Modifier.clickable(role = Role.Button) { uri.openUri(url) },
                )
            }
        }

        val tuningParts = buildList {
            maqam.tuningSystem?.name?.takeIf { it.isNotBlank() }?.let { add(it) }
            maqam.startingNote?.takeIf { it.isNotBlank() }?.let { add("Starting note $it") }
        }
        if (tuningParts.isNotEmpty()) {
            Text(
                tuningParts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (maqam.ascendingAjnas.isNotEmpty()) {
            AjnasLine("Ascending ajnās", maqam.ascendingAjnas)
        }
        if (maqam.descendingAjnas.isNotEmpty()) {
            AjnasLine("Descending ajnās", maqam.descendingAjnas)
        }

        if (maqam.modulationNeighbors.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Modulation neighbors",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    maqam.modulationNeighbors.forEach { neighbor ->
                        Text(
                            neighbor.name,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AjnasLine(label: String, items: List<MaqamJins>) {
    val summary = items.joinToString(" · ") { jins ->
        val base = listOfNotNull(jins.name.takeIf { it.isNotBlank() }, jins.nameAr?.takeIf { it.isNotBlank() })
            .joinToString(" ")
        jins.degreeText?.let { "$base (deg $it)" } ?: base
    }
    Text(
        "$label: $summary",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
internal fun WorkPoemCard(poem: WorkPoem) {
    val uri = LocalUriHandler.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    poem.title.ifBlank { "Classical poem" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                poem.author?.takeIf { it.isNotBlank() }?.let { author ->
                    Text(
                        "· $author",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            poem.url?.takeIf { it.isNotBlank() }?.let { url ->
                Text(
                    "Arabic Wikisource",
                    style = MaterialTheme.typography.labelMedium,
                    color = Ink.AccentText,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clickable(role = Role.Button) { uri.openUri(url) },
                )
            }
        }

        if (poem.excerpt.isNotBlank()) {
            Text(
                poem.excerpt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            poem.rights?.takeIf { it.isNotBlank() }?.let { rights ->
                val rightsUrl = poem.rightsUrl?.takeIf { it.isNotBlank() }
                Text(
                    rights,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rightsUrl != null) Ink.AccentText else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (rightsUrl != null) {
                        Modifier.clickable(role = Role.Button) { uri.openUri(rightsUrl) }
                    } else Modifier,
                )
            }
            if (poem.categories.isNotEmpty()) {
                Text(
                    poem.categories.take(3).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatWorkSummary(summary: WorkSummary): String = buildList {
    add("${summary.recordings} ${if (summary.recordings == 1) "recording" else "recordings"}")
    if (summary.inLibrary > 0) add("${summary.inLibrary} in your library")
    if (summary.covers > 0) add("${summary.covers} ${if (summary.covers == 1) "cover" else "covers"}")
}.joinToString(" · ")
