package app.discair.ui.album

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.discair.model.ArtistEditionHelpers
import app.discair.model.EditionIdentity
import app.discair.model.MusicWork
import app.discair.ui.theme.Ink

/** Verified edition details, attributed pressing facts, candidate pressings, and linked musical works. */
@Composable
internal fun AlbumEditionSection(
    edition: EditionIdentity,
    modifier: Modifier = Modifier,
) {
    val uri = LocalUriHandler.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Edition & Recordings",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            val badgeColor = if (edition.isConfirmed) Color(0xFF2E7D32) else Color(0xFFEF6C00)
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(badgeColor.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    if (edition.isConfirmed) "Verified edition" else "Unconfirmed edition",
                    style = MaterialTheme.typography.bodySmall,
                    color = badgeColor,
                )
            }
        }

        if (edition.isConfirmed) {
            val fields = edition.fields
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                fields.originalReleaseDate?.takeIf { it.value.isNotBlank() }?.let {
                    EditionFactRow("Original release", it.value, it.sourceUrl, uri::openUri)
                }
                fields.editionDate?.takeIf { it.value.isNotBlank() }?.let {
                    EditionFactRow("Edition date", it.value, it.sourceUrl, uri::openUri)
                }
                fields.formats?.value?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.let { list ->
                    EditionFactRow("Format", list.joinToString(", "), fields.formats.sourceUrl, uri::openUri)
                }
                fields.labelCatalogNumbers?.value?.map { it.formatted }?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.let { list ->
                    EditionFactRow("Label & Cat#", list.joinToString("; "), fields.labelCatalogNumbers.sourceUrl, uri::openUri)
                }
                fields.barcode?.takeIf { it.value.isNotBlank() }?.let {
                    EditionFactRow("Barcode", it.value, it.sourceUrl, uri::openUri)
                }
                edition.releaseMbid?.takeIf { it.isNotBlank() }?.let { mbid ->
                    Text(
                        "View pressing on MusicBrainz",
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink.AccentText,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable(role = Role.Button) { uri.openUri("https://musicbrainz.org/release/$mbid") },
                    )
                }
            }
        } else if (edition.candidates.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Multiple pressings match this album. No single edition is confirmed yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                edition.candidates.take(3).forEach { candidate ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            candidate.releaseMbid,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!candidate.sourceUrl.isNullOrBlank()) Ink.AccentText else MaterialTheme.colorScheme.onSurface,
                            modifier = if (!candidate.sourceUrl.isNullOrBlank()) {
                                Modifier.clickable(role = Role.Button) { uri.openUri(candidate.sourceUrl) }
                            } else Modifier,
                        )
                        Text(
                            "score ${candidate.score}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        val works = edition.distinctWorks
        var selectedWork by remember { mutableStateOf<MusicWork?>(null) }
        if (works.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Musical works",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                works.forEach { work ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val title = work.title?.takeIf { it.isNotBlank() } ?: work.mbid
                        val canOpenSheet = work.mbid.isNotBlank()
                        Text(
                            title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canOpenSheet || !work.sourceUrl.isNullOrBlank()) Ink.AccentText else MaterialTheme.colorScheme.onSurface,
                            modifier = when {
                                canOpenSheet -> Modifier.clickable(role = Role.Button) { selectedWork = work }
                                !work.sourceUrl.isNullOrBlank() -> Modifier.clickable(role = Role.Button) { uri.openUri(work.sourceUrl) }
                                else -> Modifier
                            },
                        )
                        ArtistEditionHelpers.formatWorkCredits(work)?.let { credits ->
                            Text(
                                credits,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        selectedWork?.let { work ->
            WorkDetailSheet(work = work, onDismiss = { selectedWork = null })
        }
    }
}

@Composable
private fun EditionFactRow(
    label: String,
    value: String,
    sourceUrl: String?,
    onOpenUrl: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = if (!sourceUrl.isNullOrBlank()) Ink.AccentText else MaterialTheme.colorScheme.onSurface,
            modifier = if (!sourceUrl.isNullOrBlank()) {
                Modifier.clickable(role = Role.Button) { onOpenUrl(sourceUrl) }
            } else Modifier,
        )
    }
}
