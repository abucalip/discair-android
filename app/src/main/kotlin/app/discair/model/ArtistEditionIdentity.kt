package app.discair.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---- Artist unified identity, multilingual metadata, and curated reference links ----

@Serializable
data class CreditedSpelling(
    val text: String = "",
    val source: String = "",
    val lang: String = "",
    @SerialName("credited_release_id") val creditedReleaseId: String = "",
)

@Serializable
data class ArtistNeighbor(
    val source: String = "",
    val kind: String = "",
    val id: String = "",
    val name: String? = null,
    val role: String? = null,
    val direction: String? = null,
    val attributes: List<String> = emptyList(),
)

@Serializable
data class LocalizedBiography(
    val bio: String = "",
    val url: String? = null,
    val source: String? = null,
)

@Serializable
data class ArtistPortrait(
    val url: String = "",
    @SerialName("source_url") val sourceUrl: String? = null,
)

@Serializable
data class ArtistContextLink(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val region: String = "",
    val url: String = "",
    val description: String = "",
)

@Serializable
data class ArtistIdentityDecisionResponse(
    @SerialName("artist_id") val artistId: String = "",
    @SerialName("other_id") val otherId: String = "",
    val action: String = "",
    @SerialName("canonical_id") val canonicalId: String? = null,
)

@Serializable
data class ArtistDiscogsAnchorResponse(
    @SerialName("artist_id") val artistId: String = "",
    @SerialName("discogs_id") val discogsId: String? = null,
)

// ---- Album edition, recording, and musical work identity ----

@Serializable
data class EditionCandidate(
    @SerialName("release_mbid") val releaseMbid: String = "",
    val score: Int = 0,
    val evidence: Map<String, Int> = emptyMap(),
    @SerialName("source_url") val sourceUrl: String? = null,
)

@Serializable
data class AttributedString(
    val value: String = "",
    @SerialName("source_url") val sourceUrl: String? = null,
)

@Serializable
data class AttributedStringList(
    val value: List<String> = emptyList(),
    @SerialName("source_url") val sourceUrl: String? = null,
)

@Serializable
data class EditionLabelCatalog(
    val label: String? = null,
    @SerialName("catalog_number") val catalogNumber: String? = null,
) {
    val formatted: String
        get() = listOfNotNull(
            label?.trim()?.takeIf { it.isNotEmpty() },
            catalogNumber?.trim()?.takeIf { it.isNotEmpty() },
        ).joinToString(" · ")
}

@Serializable
data class AttributedLabelCatalogs(
    val value: List<EditionLabelCatalog> = emptyList(),
    @SerialName("source_url") val sourceUrl: String? = null,
)

@Serializable
data class EditionFields(
    val title: AttributedString? = null,
    @SerialName("edition_date") val editionDate: AttributedString? = null,
    @SerialName("original_release_date") val originalReleaseDate: AttributedString? = null,
    @SerialName("release_group_mbid") val releaseGroupMbid: AttributedString? = null,
    val barcode: AttributedString? = null,
    val formats: AttributedStringList? = null,
    @SerialName("label_catalog_numbers") val labelCatalogNumbers: AttributedLabelCatalogs? = null,
    val sleeve: AttributedString? = null,
)

@Serializable
data class WorkCredit(
    val role: String = "",
    val name: String? = null,
    @SerialName("artist_mbid") val artistMbid: String? = null,
)

@Serializable
data class MusicWork(
    val mbid: String = "",
    val title: String? = null,
    val iswcs: List<String> = emptyList(),
    @SerialName("source_url") val sourceUrl: String? = null,
    val credits: List<WorkCredit> = emptyList(),
)

@Serializable
data class RecordingIdentity(
    @SerialName("recording_mbid") val recordingMbid: String = "",
    @SerialName("edition_mbid") val editionMbid: String = "",
    val evidence: String = "",
    @SerialName("source_url") val sourceUrl: String? = null,
    val works: List<MusicWork> = emptyList(),
)

@Serializable
data class EditionIdentity(
    val status: String = "ambiguous",
    @SerialName("release_mbid") val releaseMbid: String? = null,
    val candidates: List<EditionCandidate> = emptyList(),
    val fields: EditionFields = EditionFields(),
    val recordings: Map<String, RecordingIdentity> = emptyMap(),
) {
    val isConfirmed: Boolean get() = status.equals("confirmed", ignoreCase = true)

    val distinctWorks: List<MusicWork>
        get() = recordings.values
            .flatMap { it.works }
            .filter { it.mbid.isNotBlank() }
            .associateBy { it.mbid }
            .values
            .sortedBy { (it.title ?: it.mbid).lowercase() }
}

// ---- Pure presentation helpers ----

object ArtistEditionHelpers {
    private val langPriority = mapOf("en" to 0, "fr" to 1, "ar" to 2, "am" to 3)
    private val providerOrder = listOf("qid", "mbid", "discogs", "viaf", "isni", "bnf", "loc", "apple", "deezer")

    fun alternateSpellings(primaryName: String, spellings: List<CreditedSpelling>): List<String> {
        val seen = linkedSetOf(primaryName.trim().lowercase())
        val result = mutableListOf<String>()
        for (entry in spellings) {
            val cleaned = entry.text.trim()
            if (cleaned.isNotEmpty() && seen.add(cleaned.lowercase())) {
                result += cleaned
            }
        }
        return result
    }

    fun sortedBioLanguages(biographies: Map<String, LocalizedBiography>): List<String> =
        biographies
            .filterValues { it.bio.isNotBlank() }
            .keys
            .sortedWith(compareBy<String>({ langPriority[it.lowercase()] ?: 99 }, { it.lowercase() }))

    fun isRtlLanguage(lang: String?): Boolean {
        val code = lang?.lowercase() ?: return false
        return code == "ar" || code.startsWith("ar-") || code == "he" || code == "fa" || code == "ur"
    }

    fun formatBioSource(raw: String?): String = when (raw?.trim()?.lowercase()) {
        "apple_music" -> "Apple Music"
        "wikidata", "wikipedia" -> "Wikipedia"
        "deezer" -> "Deezer"
        null, "" -> "Wikipedia"
        else -> raw.trim()
    }

    private val contextCategoryOrder = listOf("archive", "encyclopedia", "database", "editorial")

    data class ContextLinkTab(
        val category: String,
        val title: String,
        val links: List<ArtistContextLink>,
    )

    fun normalizedContextCategory(category: String): String =
        category.trim().lowercase().ifEmpty { "archive" }

    fun groupedContextLinkTabs(links: List<ArtistContextLink>): List<ContextLinkTab> {
        val valid = links.filter { it.title.isNotBlank() && it.url.isNotBlank() }
        if (valid.isEmpty()) return emptyList()
        val buckets = linkedMapOf<String, MutableList<ArtistContextLink>>()
        for (link in valid) {
            val key = normalizedContextCategory(link.category)
            buckets.getOrPut(key) { mutableListOf() }.add(link)
        }
        val orderedKeys = buildList {
            for (known in contextCategoryOrder) {
                if (buckets.containsKey(known)) add(known)
            }
            addAll(buckets.keys.filter { it !in contextCategoryOrder }.sorted())
        }
        return orderedKeys.mapNotNull { key ->
            val items = buckets[key].orEmpty()
            if (items.isEmpty()) null else ContextLinkTab(key, formatContextTabTitle(key), items)
        }
    }

    fun formatContextTabTitle(category: String): String = when (normalizedContextCategory(category)) {
        "archive" -> "Archives & Broadcasts"
        "encyclopedia" -> "Encyclopedias"
        "database" -> "Databases"
        "editorial" -> "Criticism & Press"
        "label" -> "Reissue Labels"
        else -> category.trim().replaceFirstChar { it.uppercase() }
    }

    fun formatContextCategory(category: String): String = when (normalizedContextCategory(category)) {
        "archive" -> "Archive"
        "encyclopedia" -> "Encyclopedia"
        "database" -> "Database"
        "editorial" -> "Press"
        "label" -> "Reissue Label"
        else -> category.trim().replaceFirstChar { it.uppercase() }
    }

    fun isValidDiscogsId(raw: String): Boolean {
        val s = raw.trim()
        return s.isNotEmpty() && s.length <= 20 && s.first() != '0' && s.all { it in '0'..'9' }
    }

    data class ProviderRow(val id: String, val label: String, val value: String, val url: String?)

    fun formatProviderIds(providerIds: Map<String, List<String>>): List<ProviderRow> {
        val keys = providerIds.keys.sortedWith(compareBy<String>({ providerOrder.indexOf(it).let { i -> if (i >= 0) i else 99 } }, { it }))
        return buildList {
            for (key in keys) {
                for (value in providerIds[key].orEmpty()) {
                    if (value.isBlank()) continue
                    add(ProviderRow("$key:$value", providerLabel(key), value, providerUrl(key, value)))
                }
            }
        }
    }

    fun providerLabel(key: String): String = when (key.lowercase()) {
        "qid" -> "Wikidata"
        "mbid" -> "MusicBrainz"
        "discogs" -> "Discogs"
        "viaf" -> "VIAF"
        "isni" -> "ISNI"
        "bnf" -> "BnF"
        "loc" -> "Library of Congress"
        "apple" -> "Apple Music"
        "deezer" -> "Deezer"
        else -> key.uppercase()
    }

    fun providerUrl(key: String, value: String): String? = when (key.lowercase()) {
        "qid" -> "https://www.wikidata.org/wiki/$value"
        "mbid" -> "https://musicbrainz.org/artist/$value"
        "discogs" -> "https://www.discogs.com/artist/$value"
        "viaf" -> "https://viaf.org/viaf/$value"
        "deezer" -> "https://www.deezer.com/artist/$value"
        else -> null
    }

    fun formatEvidenceLabel(raw: String): String = when (raw.trim().lowercase()) {
        "tagged_recording" -> "Tagged"
        "acoustid" -> "Fingerprint"
        "acoustid_isrc" -> "Fingerprint & ISRC"
        "isrc" -> "ISRC"
        else -> raw.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    fun formatWorkCredits(work: MusicWork): String? {
        val parts = work.credits.mapNotNull { credit ->
            val name = credit.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val role = credit.role.trim().replaceFirstChar { it.uppercase() }
            if (role.isEmpty()) name else "$role: $name"
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    fun trackSubtitle(songId: String?, edition: EditionIdentity?): String? {
        if (songId.isNullOrBlank() || edition == null) return null
        val work = edition.recordings[songId]?.works?.firstOrNull() ?: return null
        val title = work.title?.trim()?.takeIf { it.isNotEmpty() }?.let { "Work: $it" }
        val credits = formatWorkCredits(work)
        return listOfNotNull(title, credits).takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }
}
