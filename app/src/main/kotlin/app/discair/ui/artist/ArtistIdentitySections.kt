package app.discair.ui.artist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.discair.model.ArtistContextLink
import app.discair.model.ArtistEditionHelpers
import app.discair.model.ArtistInfo
import app.discair.model.Bio
import app.discair.ui.common.Heading
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.Panel
import app.discair.ui.common.ReadMore
import app.discair.ui.common.Target
import app.discair.ui.theme.Ink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Localized artist biography with language switcher pills, RTL support for Arabic, and clickable source attribution. */
@Composable
internal fun LocalizedArtistBio(
    info: ArtistInfo?,
    fallbackBio: Bio?,
    modifier: Modifier = Modifier,
) {
    val biographies = info?.biographies.orEmpty()
    val langs = remember(biographies) { ArtistEditionHelpers.sortedBioLanguages(biographies) }
    var selectedLang by remember(info?.id, langs) { mutableStateOf<String?>(null) }

    val activeLang = selectedLang?.takeIf { biographies.containsKey(it) } ?: langs.firstOrNull()
    val localized = activeLang?.let { biographies[it] }
    val text = localized?.bio?.takeIf { it.isNotBlank() } ?: fallbackBio?.text.orEmpty()
    if (text.isBlank()) return

    val source = ArtistEditionHelpers.formatBioSource(localized?.source ?: fallbackBio?.source)
    val url = localized?.url?.takeIf { it.isNotBlank() }
    val isRtl = ArtistEditionHelpers.isRtlLanguage(activeLang)
    val uri = LocalUriHandler.current

    Column(modifier = modifier) {
        if (langs.size > 1) {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                langs.forEach { code ->
                    val active = code == activeLang
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                            )
                            .clickable(role = Role.Button) { selectedLang = code }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            code.uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (active) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            ReadMore(text)
        }

        Text(
            source,
            style = MaterialTheme.typography.bodySmall,
            color = if (url != null) Ink.AccentText else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 6.dp)
                .then(
                    if (url != null) Modifier.clickable(role = Role.Button) { uri.openUri(url) }
                    else Modifier,
                ),
        )
    }
}

/** Compact row of alternate credited spellings and localized artist names. */
@Composable
internal fun ArtistAlternateSpellingsRow(
    primaryName: String,
    info: ArtistInfo?,
    modifier: Modifier = Modifier,
) {
    val spellings = remember(primaryName, info?.creditedSpellings) {
        ArtistEditionHelpers.alternateSpellings(primaryName, info?.creditedSpellings.orEmpty())
    }
    if (spellings.isEmpty()) return

    Column(modifier = modifier) {
        Text(
            "Also credited as",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            spellings.take(12).forEach { spelling ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        spelling,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Tabbed external reference links ("Explore Further") surfaced on an owned artist page. */
@Composable
internal fun ArtistContextLinksSection(
    links: List<ArtistContextLink>,
    modifier: Modifier = Modifier,
) {
    val tabs = remember(links) { ArtistEditionHelpers.groupedContextLinkTabs(links) }
    if (tabs.isEmpty()) return
    val uri = LocalUriHandler.current
    var selectedCategory by remember(tabs) { mutableStateOf(tabs.first().category) }
    val active = tabs.firstOrNull { it.category == selectedCategory } ?: tabs.first()

    Column(modifier = modifier) {
        Heading("Explore Further", Modifier.padding(horizontal = 16.dp))
        if (tabs.size > 1) {
            val tabLabels = tabs.map { "${it.title} ${it.links.size}" }
            val selectedIdx = tabs.indexOfFirst { it.category == active.category }.coerceAtLeast(0)
            val onTabSelect: (Int) -> Unit = { idx -> selectedCategory = tabs[idx].category }
            when (app.discair.ui.theme.LocalPalette.current.layout) {
                app.discair.ui.theme.Layout.Index -> app.discair.ui.common.IndexTabs(
                    tabLabels, selectedIdx, onTabSelect, Modifier.padding(bottom = 10.dp),
                )
                app.discair.ui.theme.Layout.Gallery -> app.discair.ui.common.GalleryTabs(
                    tabLabels, selectedIdx, onTabSelect, Modifier.padding(bottom = 10.dp),
                )
                app.discair.ui.theme.Layout.Bento -> app.discair.ui.common.BentoTabs(
                    tabLabels, selectedIdx, onTabSelect, Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp),
                )
                app.discair.ui.theme.Layout.Flow -> app.discair.ui.common.FlowTabs(
                    tabLabels, selectedIdx, onTabSelect, Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp),
                )
                app.discair.ui.theme.Layout.CoverStack -> app.discair.ui.common.CoverStackTabs(
                    tabLabels, selectedIdx, onTabSelect, Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp),
                )
                else -> Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        val isSelected = idx == selectedIdx
                        val bg = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(bg)
                                .clickable(role = Role.Tab) { onTabSelect(idx) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                tabLabels[idx],
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = fg,
                            )
                        }
                    }
                }
            }
        }
        Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            active.links.forEach { link ->
                Panel(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { uri.openUri(link.url) },
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                link.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    ArtistEditionHelpers.formatContextCategory(link.category),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (link.description.isNotBlank()) {
                            Text(
                                link.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Modal sheet for viewing unified library entries, splitting/merging artist IDs, Discogs anchor, external IDs, neighbors, and portrait attribution. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArtistIdentitySheet(
    artistName: String,
    info: ArtistInfo,
    onUpdated: () -> Unit,
    onDismiss: () -> Unit,
) {
    val repo = LocalRepository.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val primaryId = info.canonicalId?.takeIf { it.isNotBlank() } ?: info.id.orEmpty()

    var discogsInput by remember(info.providerIds) {
        mutableStateOf(info.providerIds["discogs"]?.firstOrNull().orEmpty())
    }
    var mergeOtherId by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun runMutation(success: String, block: suspend () -> Unit) {
        busy = true
        statusMessage = null
        errorMessage = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
                statusMessage = success
                onUpdated()
            } catch (e: Exception) {
                errorMessage = e.message ?: "Update failed."
            } finally {
                busy = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Identity & Sources",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    artistName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            statusMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            errorMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            // Unified library entries
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Library entries",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (info.navidromeIds.size > 1 && primaryId.isNotBlank()) {
                    Text(
                        "${info.navidromeIds.size} Navidrome artist entries are unified under this page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    info.navidromeIds.forEach { memberId ->
                        Panel(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (memberId == primaryId) "Canonical · $memberId" else memberId,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (memberId != primaryId) {
                                    OutlinedButton(
                                        onClick = {
                                            runMutation("Split artist entry and blocked automatic merge.") {
                                                repo.setArtistIdentity(primaryId, memberId, "different")
                                            }
                                        },
                                        enabled = !busy,
                                        modifier = Modifier.heightIn(min = Target),
                                    ) { Text("Split") }
                                    OutlinedButton(
                                        onClick = {
                                            runMutation("Cleared manual decision for this pair.") {
                                                repo.setArtistIdentity(primaryId, memberId, "automatic")
                                            }
                                        },
                                        enabled = !busy,
                                        modifier = Modifier.heightIn(min = Target),
                                    ) { Text("Reset") }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "This page currently maps to a single library artist entry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (primaryId.isNotBlank()) {
                    OutlinedTextField(
                        value = mergeOtherId,
                        onValueChange = { mergeOtherId = it },
                        label = { Text("Merge another library artist ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            val other = mergeOtherId.trim()
                            if (other.isEmpty() || other == primaryId) {
                                errorMessage = "Enter a different library artist ID to merge."
                                return@OutlinedButton
                            }
                            runMutation("Merged library artist entry into this page.") {
                                repo.setArtistIdentity(primaryId, other, "same", canonicalId = primaryId)
                                mergeOtherId = ""
                            }
                        },
                        enabled = !busy && mergeOtherId.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = Target),
                    ) { Text("Merge into this artist") }
                }
            }

            // Discogs anchor
            if (primaryId.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Discogs anchor",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = discogsInput,
                        onValueChange = { discogsInput = it },
                        label = { Text("Numeric Discogs artist ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cleaned = discogsInput.trim()
                                if (!ArtistEditionHelpers.isValidDiscogsId(cleaned)) {
                                    errorMessage = "Enter a positive numeric Discogs artist ID."
                                    return@OutlinedButton
                                }
                                runMutation("Saved Discogs anchor $cleaned.") {
                                    repo.setArtistDiscogsAnchor(primaryId, cleaned)
                                }
                            },
                            enabled = !busy && discogsInput.isNotBlank(),
                            modifier = Modifier.weight(1f).heightIn(min = Target),
                        ) { Text("Save") }
                        OutlinedButton(
                            onClick = {
                                runMutation("Cleared Discogs anchor.") {
                                    repo.setArtistDiscogsAnchor(primaryId, null)
                                    discogsInput = ""
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f).heightIn(min = Target),
                        ) { Text("Clear") }
                    }
                }
            }

            // Verified external IDs
            val providerRows = remember(info.providerIds) { ArtistEditionHelpers.formatProviderIds(info.providerIds) }
            if (providerRows.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Verified external IDs",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    providerRows.forEach { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                row.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                row.value,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (row.url != null) Ink.AccentText else MaterialTheme.colorScheme.onSurface,
                                modifier = if (row.url != null) Modifier.clickable(role = Role.Button) { uri.openUri(row.url) } else Modifier,
                            )
                        }
                    }
                }
            }

            // Related people & labels
            val neighbors = remember(info.neighbors) { info.neighbors.filter { !it.name.isNullOrBlank() }.take(12) }
            if (neighbors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Related people & labels",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    neighbors.forEach { neighbor ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(neighbor.name.orEmpty(), style = MaterialTheme.typography.bodySmall)
                            neighbor.role?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Portrait attribution
            info.portrait?.sourceUrl?.takeIf { it.isNotBlank() }?.let { sourceUrl ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Portrait attribution",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "View portrait source on Wikimedia Commons",
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink.AccentText,
                        modifier = Modifier.clickable(role = Role.Button) { uri.openUri(sourceUrl) },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
