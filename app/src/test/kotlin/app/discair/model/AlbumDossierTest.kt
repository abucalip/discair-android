package app.discair.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumDossierTest {
    private val sampleDossierJson = """
    {
      "album": {"mbid": "rel-1", "canonical_name": "Kind of Blue", "type": "release", "owned": true},
      "release_group": {"mbid": "rg-1", "canonical_name": "Kind of Blue", "type": "release_group", "owned": true},
      "release_family": {
        "editions": [
          {
            "release": {"mbid": "rel-1", "title": "Kind of Blue", "owned": true},
            "date": "1959-08-17",
            "country": "US",
            "status": "Official",
            "track_count": 5,
            "formats": "12\" Vinyl",
            "catalogue": [{"label": {"mbid": "lbl-1", "name": "Columbia"}, "catalogue_number": "CL 1355", "source": "musicbrainz_dump"}]
          },
          {
            "release": {"mbid": "rel-2", "title": "Kind of Blue (Reissue)", "owned": false},
            "date": "1997-03-04",
            "country": "US",
            "status": "Official",
            "track_count": 6,
            "formats": "CD",
            "catalogue": [{"label": {"mbid": "lbl-1", "name": "Columbia"}, "catalogue_number": "CK 64935", "source": "musicbrainz_dump"}]
          }
        ]
      },
      "people": [
        {
          "entity": {"mbid": "p-1", "canonical_name": "John Coltrane", "type": "artist", "owned": true},
          "credits": [
            {"relation": "instrument", "role": "tenor saxophone", "track": "So What", "valid_from": "1959-03-02", "valid_to": "1959-03-02", "source": "musicbrainz_dump"}
          ]
        },
        {
          "entity": {"mbid": "p-2", "canonical_name": "Teo Macero", "type": "artist", "owned": false},
          "credits": [
            {"relation": "producer", "role": "producer", "source": "musicbrainz_dump"}
          ]
        }
      ],
      "labels": [
        {
          "entity": {"mbid": "lbl-1", "canonical_name": "Columbia", "type": "label", "owned": false},
          "credits": [{"relation": "released_on", "source": "musicbrainz_dump"}]
        }
      ],
      "recording_places": [
        {
          "entity": {"mbid": "plc-1", "canonical_name": "Columbia 30th Street Studio", "type": "place", "owned": false},
          "relation": "recorded_at",
          "role": null,
          "track": "So What",
          "valid_from": "1959-03-02",
          "valid_to": "1959-04-22",
          "source": "musicbrainz_dump"
        }
      ],
      "credits_truncated": false,
      "sources": {"musicbrainz_dump": {"coverage": "loaded", "dump_timestamp": "2026-12-01"}},
      "not_loaded": ["cover_art_variants"]
    }
    """.trimIndent()

    @Test
    fun `parses full album dossier with places, labels, editions, and credits`() {
        val dossier = parseAlbumDossier(sampleDossierJson)
        assertNotNull(dossier)
        dossier!!

        assertTrue(dossier.hasDetails)
        assertFalse(dossier.isEmpty)
        assertEquals("loaded", dossier.coverage)
        assertEquals(listOf("cover_art_variants"), dossier.notLoaded)
        assertFalse(dossier.truncated)

        assertEquals(2, dossier.groups.size)
        val sax = dossier.groups.first { it.role == "Tenor saxophone" }
        assertEquals(1, sax.people.size)
        assertEquals("John Coltrane", sax.people[0].name)
        assertTrue(sax.people[0].owned)
        assertEquals(listOf("So What"), sax.people[0].tracks)
        assertEquals("1959-03-02", sax.people[0].dates)
        assertEquals("John Coltrane (So What · 1959-03-02)", AlbumDossierFormat.personDisplay(sax.people[0]))

        assertEquals(1, dossier.recordingPlaces.size)
        val place = dossier.recordingPlaces[0]
        assertEquals("Recorded at", place.relation)
        assertEquals("1959-03-02–1959-04-22", place.dates)
        assertEquals(
            "Columbia 30th Street Studio (1959-03-02–1959-04-22) — So What",
            AlbumDossierFormat.placeLine(place),
        )

        assertEquals(1, dossier.labels.size)
        assertEquals("Columbia", dossier.labels[0].name)
        assertEquals(listOf("CL 1355", "CK 64935"), dossier.labels[0].catalogueNumbers)

        assertEquals(2, dossier.editions.size)
        assertTrue(dossier.editions[0].owned)
        assertTrue(dossier.editions[0].summary.contains("12\" Vinyl"))
        assertTrue(dossier.editions[0].summary.contains("CL 1355"))
    }

    @Test
    fun `formats long track lists concisely for people and places`() {
        val person = ExtendedCreditPerson(
            name = "Bill Evans",
            tracks = listOf("So What", "Freddie Freeloader", "Blue in Green"),
            dates = "1959-03-02",
        )
        assertEquals("Bill Evans (3 tracks · 1959-03-02)", AlbumDossierFormat.personDisplay(person))

        val place = AlbumRecordingPlace(
            id = "p1",
            name = "30th Street Studio",
            mbid = "plc-1",
            relation = "Recorded at",
            dates = null,
            tracks = listOf("A", "B", "C", "D"),
        )
        assertEquals("30th Street Studio — 4 tracks", AlbumDossierFormat.placeLine(place))
    }

    @Test
    fun `returns null on invalid json`() {
        assertNull(parseAlbumDossier("not json"))
    }
}
