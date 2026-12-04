package app.discair.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** One artist entry in an artist page's `influences` section (`influenced_by` or `influenced`). */
data class ArtistInfluenceItem(
    val id: Int,
    val mbid: String?,
    val name: String,
    val owned: Boolean,
    val source: String?,
    val sourceUrl: String?,
)

/** The `influences` section of an artist page (`GET /api/search/artist/{key}`). */
data class ArtistInfluencesSection(
    val available: Boolean,
    val complete: Boolean,
    val reason: String?,
    val influencedBy: List<ArtistInfluenceItem>,
    val influenced: List<ArtistInfluenceItem>,
)

/** One owned artist influenced by a Missing Root. */
data class MissingRootOwnedArtist(
    val id: Int,
    val mbid: String?,
    val name: String,
    val sourceUrl: String?,
)

/** One card returned by `GET /api/insights/missing-roots`. */
data class MissingRootCard(
    val kind: String,
    val key: String,
    val entityId: Int,
    val mbid: String?,
    val name: String,
    val count: Int,
    val summary: String,
    val influencedOwned: List<MissingRootOwnedArtist>,
)

/** Response from `GET /api/insights/missing-roots`. */
data class MissingRootsResponse(
    val cards: List<MissingRootCard>,
    val total: Int,
)

private fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

private fun JsonObject.bool(key: String, default: Boolean = false): Boolean =
    (this[key] as? JsonPrimitive)?.booleanOrNull ?: default

private fun JsonObject.num(key: String, default: Int = 0): Int =
    (this[key] as? JsonPrimitive)?.intOrNull ?: default

private fun parseInfluenceItems(obj: JsonObject, key: String): List<ArtistInfluenceItem> {
    val arr = obj[key] as? JsonArray ?: return emptyList()
    return arr.mapNotNull { el ->
        val item = el as? JsonObject ?: return@mapNotNull null
        val name = item.str("name") ?: return@mapNotNull null
        ArtistInfluenceItem(
            id = item.num("id"),
            mbid = item.str("mbid"),
            name = name,
            owned = item.bool("owned"),
            source = item.str("source"),
            sourceUrl = item.str("source_url"),
        )
    }
}

fun parseArtistInfluences(obj: JsonObject?): ArtistInfluencesSection {
    if (obj == null) {
        return ArtistInfluencesSection(false, false, null, emptyList(), emptyList())
    }
    return ArtistInfluencesSection(
        available = obj.bool("available"),
        complete = obj.bool("complete"),
        reason = obj.str("reason"),
        influencedBy = parseInfluenceItems(obj, "influenced_by"),
        influenced = parseInfluenceItems(obj, "influenced"),
    )
}

fun parseMissingRoots(obj: JsonObject?): MissingRootsResponse {
    if (obj == null) return MissingRootsResponse(emptyList(), 0)
    val arr = obj["cards"] as? JsonArray
    val cards = arr?.mapNotNull { el ->
        val c = el as? JsonObject ?: return@mapNotNull null
        val key = c.str("key") ?: return@mapNotNull null
        val name = c.str("name") ?: return@mapNotNull null
        val owned = (c["influenced_owned"] as? JsonArray)?.mapNotNull { oEl ->
            val o = oEl as? JsonObject ?: return@mapNotNull null
            val oName = o.str("name") ?: return@mapNotNull null
            MissingRootOwnedArtist(
                id = o.num("id"),
                mbid = o.str("mbid"),
                name = oName,
                sourceUrl = o.str("source_url"),
            )
        } ?: emptyList()
        MissingRootCard(
            kind = c.str("kind") ?: "missing_roots",
            key = key,
            entityId = c.num("entity_id"),
            mbid = c.str("mbid"),
            name = name,
            count = c.num("count", owned.size),
            summary = c.str("summary") ?: "",
            influencedOwned = owned,
        )
    } ?: emptyList()
    return MissingRootsResponse(cards = cards, total = obj.num("total", cards.size))
}
