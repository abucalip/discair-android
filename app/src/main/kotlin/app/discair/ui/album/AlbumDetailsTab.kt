package app.discair.ui.album

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.discair.model.AlbumDossier
import app.discair.model.AlbumDossierFormat
import app.discair.model.EditionIdentity
import app.discair.ui.common.Load
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.Target
import app.discair.ui.common.rememberLoad

private const val MAX_EDITIONS_SHOWN = 10

/**
 * Enriched album Details tab reflecting the macOS album dossier:
 * album description at the top, followed by edition identity, recording places,
 * labels & catalogue numbers, and release family editions.
 */
@Composable
internal fun DetailsTab(
    navidromeId: String?,
    rgid: String?,
    editionIdentity: EditionIdentity? = null,
    modifier: Modifier = Modifier,
    hasDescription: Boolean = false,
    descriptionHeader: (@Composable () -> Unit)? = null,
) {
    val repo = LocalRepository.current
    val loaded = rememberLoad<AlbumDossier?>(navidromeId, rgid) { repo.albumDossier(navidromeId, rgid) }
    val hasHeaderContent = hasDescription || editionIdentity != null
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        descriptionHeader?.invoke()
        if (editionIdentity != null) {
            AlbumEditionSection(editionIdentity)
        }
        when (val state = loaded.state) {
            Load.Loading -> {
                if (!hasHeaderContent) {
                    Text(
                        "Loading details…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            is Load.Failed -> {
                if (!hasHeaderContent) {
                    Text(
                        "Details could not be loaded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = loaded.reload, Modifier.heightIn(min = Target)) {
                        Text("Try again")
                    }
                }
            }
            is Load.Ready -> {
                val dossier = state.value
                if (dossier != null && dossier.hasDetails) {
                    AlbumDossierSections(dossier)
                } else if (!hasHeaderContent) {
                    val emptyMessage = when (dossier?.coverage) {
                        "pending" -> "Knowledge base details are not loaded yet."
                        "no_relationships_in_slice" -> "No details in the current knowledge slice for this album."
                        else -> "No details found for this album."
                    }
                    Text(
                        emptyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Album Credits tab reflecting the macOS album dossier:
 * extended credits (sidemen/instruments, producers, engineers) with track attribution and dates.
 */
@Composable
internal fun CreditsTab(
    navidromeId: String?,
    rgid: String?,
    modifier: Modifier = Modifier,
) {
    val repo = LocalRepository.current
    val loaded = rememberLoad<AlbumDossier?>(navidromeId, rgid) { repo.albumDossier(navidromeId, rgid) }
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (val state = loaded.state) {
            Load.Loading -> {
                Text(
                    "Loading credits…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is Load.Failed -> {
                Text(
                    "Credits could not be loaded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = loaded.reload, Modifier.heightIn(min = Target)) {
                    Text("Try again")
                }
            }
            is Load.Ready -> {
                val dossier = state.value
                if (dossier != null && dossier.groups.isNotEmpty()) {
                    AlbumCreditsSection(dossier)
                } else {
                    val emptyMessage = when (dossier?.coverage) {
                        "pending" -> "Knowledge base credits are not loaded yet."
                        "no_relationships_in_slice" -> "No credits in the current knowledge slice for this album."
                        else -> "No credits found for this album."
                    }
                    Text(
                        emptyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AlbumDossierSections(
    dossier: AlbumDossier,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (dossier.recordingPlaces.isNotEmpty()) {
            DossierSection("Recording places") {
                dossier.recordingPlaces.forEach { place ->
                    DossierRow(
                        label = place.relation,
                        value = AlbumDossierFormat.placeLine(place),
                    )
                }
            }
        }
        if (dossier.labels.isNotEmpty()) {
            DossierSection("Labels and catalogue") {
                dossier.labels.forEach { label ->
                    DossierRow(
                        label = label.name,
                        value = if (label.catalogueNumbers.isEmpty()) "—" else label.catalogueNumbers.joinToString(", "),
                    )
                }
            }
        }
        if (dossier.editions.isNotEmpty()) {
            DossierSection("Release family") {
                dossier.editions.take(MAX_EDITIONS_SHOWN).forEach { edition ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                edition.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (edition.owned) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        "Owned",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Text(
                            edition.summary.ifEmpty { "—" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AlbumCreditsSection(
    dossier: AlbumDossier,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DossierSection("Credits") {
            dossier.groups.forEach { group ->
                DossierRow(
                    label = group.role,
                    value = group.people.joinToString(", ") { AlbumDossierFormat.personDisplay(it) },
                )
            }
            if (dossier.truncated) {
                Text(
                    "The list is cut short; the knowledge base holds more.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun DossierSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

@Composable
private fun DossierRow(
    label: String,
    value: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
