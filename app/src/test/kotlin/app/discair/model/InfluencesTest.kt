package app.discair.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InfluencesTest {
    @Test
    fun parsesArtistInfluencesSection() {
        val obj = Json.parseToJsonElement(
            """
            {
              "available": true,
              "complete": true,
              "reason": null,
              "influenced_by": [
                {"id": 2, "mbid": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", "name": "Talking Heads", "owned": false, "source": "wikidata", "source_url": "https://www.wikidata.org/wiki/Q44190#P737"}
              ],
              "influenced": [
                {"id": 4, "mbid": "dddddddd-dddd-dddd-dddd-dddddddddddd", "name": "Alt-J", "owned": true, "source": "wikidata", "source_url": null}
              ]
            }
            """.trimIndent()
        ).jsonObject
        val section = parseArtistInfluences(obj)
        assertTrue(section.available)
        assertEquals(listOf("Talking Heads"), section.influencedBy.map { it.name })
        assertFalse(section.influencedBy.first().owned)
        assertEquals(listOf("Alt-J"), section.influenced.map { it.name })
        assertTrue(section.influenced.first().owned)
    }

    @Test
    fun parsesMissingRootsResponse() {
        val obj = Json.parseToJsonElement(
            """
            {
              "cards": [
                {
                  "kind": "missing_roots",
                  "key": "missing_roots:bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                  "entity_id": 2,
                  "mbid": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                  "name": "Talking Heads",
                  "count": 2,
                  "summary": "Influenced 2 artists in your library",
                  "influenced_owned": [
                    {"id": 1, "mbid": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "name": "Radiohead", "source_url": null},
                    {"id": 3, "mbid": "cccccccc-cccc-cccc-cccc-cccccccccccc", "name": "LCD Soundsystem", "source_url": null}
                  ]
                }
              ],
              "total": 1
            }
            """.trimIndent()
        ).jsonObject
        val response = parseMissingRoots(obj)
        assertEquals(1, response.total)
        assertEquals("Talking Heads", response.cards.first().name)
        assertEquals(listOf("Radiohead", "LCD Soundsystem"), response.cards.first().influencedOwned.map { it.name })
    }

    @Test
    fun pathKindIncludesInfluencePath() {
        assertEquals("influence_path", PathKind.InfluencePath.wire)
        assertEquals("Influences", PathKind.InfluencePath.label)
    }
}
