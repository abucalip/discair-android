package app.discair.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** One person credited under a role, with optional track attribution and dates from the knowledge base. */
data class ExtendedCreditPerson(
    val name: String,
    val mbid: String = "",
    val owned: Boolean = false,
    val tracks: List<String> = emptyList(),
    val dates: String? = null,
)

/** One role of the extended credits with the people who hold it, from the knowledge base. */
data class ExtendedCreditGroup(
    val role: String,
    val names: List<String>,
    val people: List<ExtendedCreditPerson> = names.map { ExtendedCreditPerson(name = it) },
)

/** One studio, venue, event, or area where tracks on the album were recorded. */
data class AlbumRecordingPlace(
    val id: String,
    val name: String,
    val mbid: String,
    val relation: String,
    val dates: String?,
    val tracks: List<String>,
)

/** One record label linked to the album, with any catalogue numbers from the release family. */
data class AlbumLabelCredit(
    val name: String,
    val mbid: String,
    val catalogueNumbers: List<String>,
)

/** One edition in the album's release family. */
data class AlbumEditionRow(
    val id: String,
    val title: String,
    val owned: Boolean,
    val summary: String,
)

/**
 * Full album dossier returned by `GET /api/knowledge/album`: recording places, labels & catalogue numbers,
 * release family editions, and extended credits (sidemen/instruments, producers, engineers) with track
 * attribution and dates.
 */
data class AlbumDossier(
    val groups: List<ExtendedCreditGroup> = emptyList(),
    val recordingPlaces: List<AlbumRecordingPlace> = emptyList(),
    val labels: List<AlbumLabelCredit> = emptyList(),
    val editions: List<AlbumEditionRow> = emptyList(),
    val coverage: String? = null,
    val notLoaded: List<String> = emptyList(),
    val truncated: Boolean = false,
) {
    val hasDetails: Boolean get() = recordingPlaces.isNotEmpty() || labels.isNotEmpty() || editions.isNotEmpty()
    val isEmpty: Boolean get() = groups.isEmpty() && !hasDetails
}

object AlbumDossierFormat {
    fun placeLine(p: AlbumRecordingPlace): String = buildList {
        add(p.name)
        if (!p.dates.isNullOrBlank()) add("(${p.dates})")
        if (p.tracks.isNotEmpty()) {
            val trackText = if (p.tracks.size <= 3) p.tracks.joinToString(", ") else "${p.tracks.size} tracks"
            add("— $trackText")
        }
    }.joinToString(" ")

    fun personDisplay(p: ExtendedCreditPerson): String {
        val details = buildList {
            if (p.tracks.isNotEmpty()) {
                add(if (p.tracks.size <= 2) p.tracks.joinToString(", ") else "${p.tracks.size} tracks")
            }
            if (!p.dates.isNullOrBlank()) add(p.dates)
        }
        return if (details.isEmpty()) p.name else "${p.name} (${details.joinToString(" · ")})"
    }

    internal fun dateRange(from: String?, to: String?): String? {
        val a = from?.trim().orEmpty()
        val b = to?.trim().orEmpty()
        if (a.isEmpty() && b.isEmpty()) return null
        if (a.isEmpty()) return b
        if (b.isEmpty() || a == b) return a
        return "$a–$b"
    }

    internal fun formatRelation(raw: String?): String {
        val cleaned = raw.orEmpty().replace('_', ' ').trim()
        if (cleaned.isEmpty()) return "Recorded at"
        return cleaned.replaceFirstChar { it.uppercaseChar() }
    }
}

private data class RawCatalogueEntry(
    val labelMbid: String?,
    val labelName: String?,
    val catalogueNumber: String?,
)

private data class RawEdition(
    val mbid: String,
    val title: String,
    val owned: Boolean,
    val date: String?,
    val country: String?,
    val status: String?,
    val trackCount: Int?,
    val formats: String?,
    val catalogue: List<RawCatalogueEntry>,
)

/** Parses the JSON body from `GET /api/knowledge/album`. Returns `null` if the payload is not a JSON object. */
fun parseAlbumDossier(body: String): AlbumDossier? {
    val root = try {
        Json.parseToJsonElement(body).jsonObject
    } catch (_: Exception) {
        return null
    }

    val rawEditions = parseEditions(root)
    val groups = parseCreditGroups(root["people"] as? JsonArray)
    val recordingPlaces = parseRecordingPlaces(root["recording_places"] as? JsonArray)
    val labels = parseLabels(root["labels"] as? JsonArray, rawEditions)
    val editions = buildEditionRows(rawEditions)
    val coverage = (root["sources"] as? JsonObject)
        ?.get("musicbrainz_dump")?.let { it as? JsonObject }
        ?.text("coverage")
    val notLoaded = (root["not_loaded"] as? JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
        .orEmpty()
    val truncated = root.flag("credits_truncated")

    return AlbumDossier(
        groups = groups,
        recordingPlaces = recordingPlaces,
        labels = labels,
        editions = editions,
        coverage = coverage,
        notLoaded = notLoaded,
        truncated = truncated,
    )
}

private fun parseCreditGroups(peopleArray: JsonArray?): List<ExtendedCreditGroup> {
    if (peopleArray == null) return emptyList()
    data class MutablePerson(
        val name: String,
        val mbid: String,
        val owned: Boolean,
        val tracks: MutableList<String>,
        var dates: String?,
    )

    val roleOrder = mutableListOf<String>()
    val byRole = mutableMapOf<String, MutableList<String>>()
    val detail = mutableMapOf<String, MutableMap<String, MutablePerson>>()

    for (item in peopleArray) {
        val obj = item as? JsonObject ?: continue
        val entity = obj["entity"] as? JsonObject ?: continue
        val name = entity.text("canonical_name") ?: entity.text("name") ?: continue
        val mbid = entity.text("mbid").orEmpty()
        val owned = entity.flag("owned")
        val credits = obj["credits"] as? JsonArray ?: continue

        for (creditEl in credits) {
            val credit = creditEl as? JsonObject ?: continue
            val rawRole = credit.text("role")?.takeIf(String::isNotBlank)
                ?: credit.text("relation")?.replace('_', ' ')?.trim()?.takeIf(String::isNotBlank)
                ?: continue
            val role = rawRole.replaceFirstChar { it.uppercaseChar() }
            if (byRole[role] == null) {
                roleOrder.add(role)
                byRole[role] = mutableListOf()
                detail[role] = mutableMapOf()
            }
            val key = name.lowercase()
            val roleDetail = detail[role]!!
            val dates = AlbumDossierFormat.dateRange(credit.text("valid_from"), credit.text("valid_to"))
            val existing = roleDetail[key] ?: MutablePerson(name, mbid, owned, mutableListOf(), dates).also {
                byRole[role]!!.add(key)
                roleDetail[key] = it
            }
            val track = credit.text("track")?.trim()
            if (!track.isNullOrEmpty() && existing.tracks.none { it.equals(track, ignoreCase = true) }) {
                existing.tracks.add(track)
            }
            if (existing.dates == null && dates != null) {
                existing.dates = dates
            }
        }
    }

    return roleOrder.withIndex()
        .sortedWith(compareByDescending<IndexedValue<String>> { byRole[it.value]!!.size }.thenBy { it.index })
        .map { (_, role) ->
            val rows = byRole[role]!!.mapNotNull { detail[role]?.get(it) }
            val entries = rows.map {
                ExtendedCreditPerson(
                    name = it.name,
                    mbid = it.mbid,
                    owned = it.owned,
                    tracks = it.tracks.toList(),
                    dates = it.dates,
                )
            }
            ExtendedCreditGroup(role = role, names = entries.map { it.name }, people = entries)
        }
}

private fun parseRecordingPlaces(placesArray: JsonArray?): List<AlbumRecordingPlace> {
    if (placesArray == null) return emptyList()
    data class MutablePlace(
        val name: String,
        val mbid: String,
        val relation: String,
        val dates: String?,
        val tracks: MutableList<String>,
    )

    val order = mutableListOf<String>()
    val grouped = mutableMapOf<String, MutablePlace>()

    for (item in placesArray) {
        val obj = item as? JsonObject ?: continue
        val entity = obj["entity"] as? JsonObject ?: continue
        val name = (entity.text("canonical_name") ?: entity.text("name"))?.trim().orEmpty()
        if (name.isEmpty()) continue
        val mbid = entity.text("mbid").orEmpty()
        val rel = AlbumDossierFormat.formatRelation(
            obj.text("role")?.takeIf(String::isNotBlank) ?: obj.text("relation"),
        )
        val dates = AlbumDossierFormat.dateRange(obj.text("valid_from"), obj.text("valid_to"))
        val key = "${if (mbid.isEmpty()) name.lowercase() else mbid}|${rel.lowercase()}|${dates.orEmpty()}"
        val existing = grouped[key] ?: MutablePlace(name, mbid, rel, dates, mutableListOf()).also {
            order.add(key)
            grouped[key] = it
        }
        val track = obj.text("track")?.trim()
        if (!track.isNullOrEmpty() && existing.tracks.none { it.equals(track, ignoreCase = true) }) {
            existing.tracks.add(track)
        }
    }

    return order.mapNotNull { key ->
        val g = grouped[key] ?: return@mapNotNull null
        AlbumRecordingPlace(
            id = key,
            name = g.name,
            mbid = g.mbid,
            relation = g.relation,
            dates = g.dates,
            tracks = g.tracks.toList(),
        )
    }
}

private fun parseEditions(root: JsonObject): List<RawEdition> {
    val family = root["release_family"] as? JsonObject ?: return emptyList()
    val editionsArray = family["editions"] as? JsonArray ?: return emptyList()
    return editionsArray.mapNotNull { item ->
        val obj = item as? JsonObject ?: return@mapNotNull null
        val release = obj["release"] as? JsonObject ?: return@mapNotNull null
        val title = release.text("title")?.takeIf(String::isNotBlank) ?: return@mapNotNull null
        val catalogue = (obj["catalogue"] as? JsonArray)?.mapNotNull { catEl ->
            val catObj = catEl as? JsonObject ?: return@mapNotNull null
            val labelObj = catObj["label"] as? JsonObject
            RawCatalogueEntry(
                labelMbid = labelObj?.text("mbid"),
                labelName = labelObj?.text("name"),
                catalogueNumber = catObj.text("catalogue_number"),
            )
        }.orEmpty()
        RawEdition(
            mbid = release.text("mbid").orEmpty(),
            title = title,
            owned = release.flag("owned"),
            date = obj.text("date"),
            country = obj.text("country"),
            status = obj.text("status"),
            trackCount = (obj["track_count"] as? JsonPrimitive)?.intOrNull,
            formats = obj.text("formats"),
            catalogue = catalogue,
        )
    }
}

private fun parseLabels(labelsArray: JsonArray?, editions: List<RawEdition>): List<AlbumLabelCredit> {
    data class MutableLabel(val name: String, var mbid: String, val cats: MutableList<String>)
    val order = mutableListOf<String>()
    val map = mutableMapOf<String, MutableLabel>()

    fun add(name: String, mbid: String, cat: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val key = trimmed.lowercase()
        val entry = map[key] ?: MutableLabel(trimmed, mbid, mutableListOf()).also {
            order.add(key)
            map[key] = it
        }
        if (entry.mbid.isEmpty() && mbid.isNotEmpty()) entry.mbid = mbid
        val c = cat?.trim().orEmpty()
        if (c.isNotEmpty() && entry.cats.none { it.equals(c, ignoreCase = true) }) {
            entry.cats.add(c)
        }
    }

    labelsArray?.forEach { item ->
        val obj = item as? JsonObject ?: return@forEach
        val entity = obj["entity"] as? JsonObject ?: return@forEach
        val name = entity.text("canonical_name") ?: entity.text("name") ?: return@forEach
        add(name, entity.text("mbid").orEmpty(), null)
    }

    val ownedFirst = editions.sortedByDescending { it.owned }
    for (e in ownedFirst) {
        for (c in e.catalogue) {
            val name = c.labelName ?: continue
            add(name, c.labelMbid.orEmpty(), c.catalogueNumber)
        }
    }

    return order.mapNotNull { key ->
        val e = map[key] ?: return@mapNotNull null
        AlbumLabelCredit(name = e.name, mbid = e.mbid, catalogueNumbers = e.cats.toList())
    }
}

private fun buildEditionRows(editions: List<RawEdition>): List<AlbumEditionRow> {
    val sorted = editions.sortedWith(
        compareByDescending<RawEdition> { it.owned }.thenBy { it.date ?: "9999" },
    )
    return sorted.mapIndexed { idx, e ->
        val parts = buildList {
            if (!e.date.isNullOrBlank()) add(e.date)
            if (!e.country.isNullOrBlank()) add(e.country)
            if (!e.formats.isNullOrBlank()) add(e.formats)
            if (!e.status.isNullOrBlank() && !e.status.equals("Official", ignoreCase = true)) add(e.status)
            if (e.trackCount != null && e.trackCount > 0) add("${e.trackCount} tracks")
            val cats = e.catalogue.mapNotNull { it.catalogueNumber?.trim()?.takeIf(String::isNotEmpty) }
            if (cats.isNotEmpty()) add(cats.joinToString(", "))
        }
        val id = e.mbid.ifEmpty { "$idx-${e.title}" }
        AlbumEditionRow(id = id, title = e.title, owned = e.owned, summary = parts.joinToString(" · "))
    }
}

private fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.takeIf { it.isNotBlank() }

private fun JsonObject.flag(key: String): Boolean =
    (this[key] as? JsonPrimitive)?.booleanOrNull == true
