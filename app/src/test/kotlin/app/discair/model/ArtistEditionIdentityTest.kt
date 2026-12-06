package app.discair.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistEditionIdentityTest {
    @Test
    fun artistPageDecodesUnifiedIdentityLocalizedBiosAndContextLinks() {
        val raw = """
            {
              "sections": {
                "artist": {
                  "available": true,
                  "artist": {
                    "id": "ar-1",
                    "name": "Oum Kalthoum",
                    "owned": true,
                    "album_count": 4,
                    "canonical_id": "ar-1",
                    "canonical_key": "oum kalthoum",
                    "navidrome_ids": ["ar-1", "ar-2"],
                    "credited_spellings": [
                      {"text": "Oum Kalthoum", "source": "navidrome", "lang": "", "credited_release_id": ""},
                      {"text": "أم كلثوم", "source": "wikidata", "lang": "ar", "credited_release_id": ""},
                      {"text": "Umm Kulthum", "source": "musicbrainz", "lang": "en", "credited_release_id": ""}
                    ],
                    "provider_ids": {
                      "qid": ["Q46909"],
                      "mbid": ["11111111-1111-4111-8111-111111111111"],
                      "discogs": ["12345"]
                    },
                    "neighbors": [
                      {"source": "musicbrainz", "kind": "label", "id": "lbl-1", "name": "Sono Cairo", "role": "release label"}
                    ],
                    "biographies": {
                      "en": {"bio": "Egyptian singer and songwriter.", "url": "https://en.wikipedia.org/wiki/Umm_Kulthum", "source": "wikipedia"},
                      "ar": {"bio": "مطربة وممثلة مصرية.", "url": "https://ar.wikipedia.org/wiki/%D8%A3%D9%85_%D9%83%D9%84%D8%AB%D9%88%D9%85", "source": "wikipedia"}
                    },
                    "portrait": {
                      "url": "/api/library/artists/ar-1/portrait",
                      "source_url": "https://commons.wikimedia.org/wiki/File:Umm_Kulthum.jpg"
                    },
                    "context_links": [
                      {
                        "id": "amar",
                        "title": "AMAR Foundation",
                        "category": "archive",
                        "region": "arab",
                        "url": "https://www.amar-foundation.org/",
                        "description": "Historical recordings and essays."
                      }
                    ]
                  }
                }
              },
              "done": {"partial": false}
            }
        """.trimIndent()

        val page = ApiJson.decodeFromString(ArtistPage.serializer(), raw)
        val artist = page.sections.artist.artist!!
        assertEquals("ar-1", artist.canonicalId)
        assertEquals("oum kalthoum", artist.canonicalKey)
        assertEquals(listOf("ar-1", "ar-2"), artist.navidromeIds)
        assertEquals(
            listOf("أم كلثوم", "Umm Kulthum"),
            ArtistEditionHelpers.alternateSpellings(artist.name, artist.creditedSpellings),
        )
        assertEquals(listOf("en", "ar"), ArtistEditionHelpers.sortedBioLanguages(artist.biographies))
        assertEquals("https://commons.wikimedia.org/wiki/File:Umm_Kulthum.jpg", artist.portrait?.sourceUrl)
        assertEquals(1, artist.contextLinks.size)
        assertEquals("AMAR Foundation", artist.contextLinks[0].title)
    }

    @Test
    fun albumPageDecodesConfirmedEditionAndWorks() {
        val raw = """
            {
              "sections": {
                "album": {
                  "available": true,
                  "album": {
                    "id": "alb-1",
                    "name": "Enta Omri",
                    "artist": "Oum Kalthoum",
                    "owned": true,
                    "release_group_mbid": "22222222-2222-4222-8222-222222222222",
                    "edition_identity": {
                      "status": "confirmed",
                      "release_mbid": "33333333-3333-4333-8333-333333333333",
                      "candidates": [
                        {
                          "release_mbid": "33333333-3333-4333-8333-333333333333",
                          "score": 190,
                          "evidence": {"barcode": 150, "tracklist_durations": 40},
                          "source_url": "https://musicbrainz.org/release/33333333-3333-4333-8333-333333333333"
                        }
                      ],
                      "fields": {
                        "original_release_date": {
                          "value": "1964",
                          "source_url": "https://musicbrainz.org/release-group/22222222-2222-4222-8222-222222222222"
                        },
                        "edition_date": {
                          "value": "1998-05-01",
                          "source_url": "https://musicbrainz.org/release/33333333-3333-4333-8333-333333333333"
                        },
                        "formats": {
                          "value": ["CD"],
                          "source_url": "https://musicbrainz.org/release/33333333-3333-4333-8333-333333333333"
                        },
                        "label_catalog_numbers": {
                          "value": [{"label": "Sono Cairo", "catalog_number": "SC 101"}],
                          "source_url": "https://musicbrainz.org/release/33333333-3333-4333-8333-333333333333"
                        },
                        "barcode": {
                          "value": "0123456789012",
                          "source_url": "https://musicbrainz.org/release/33333333-3333-4333-8333-333333333333"
                        }
                      },
                      "recordings": {
                        "song-1": {
                          "recording_mbid": "44444444-4444-4444-8444-444444444444",
                          "edition_mbid": "33333333-3333-4333-8333-333333333333",
                          "evidence": "acoustid_isrc",
                          "source_url": "https://musicbrainz.org/recording/44444444-4444-4444-8444-444444444444",
                          "works": [
                            {
                              "mbid": "55555555-5555-4555-8555-555555555555",
                              "title": "Enta Omri",
                              "iswcs": ["T-000.000.001-0"],
                              "source_url": "https://musicbrainz.org/work/55555555-5555-4555-8555-555555555555",
                              "credits": [
                                {"role": "composer", "name": "Mohammed Abdel Wahab", "artist_mbid": "66666666-6666-4666-8666-666666666666"}
                              ]
                            }
                          ]
                        }
                      }
                    }
                  }
                }
              },
              "done": {"partial": false}
            }
        """.trimIndent()

        val page = ApiJson.decodeFromString(AlbumPage.serializer(), raw)
        val edition = page.sections.album.album!!.editionIdentity!!
        assertTrue(edition.isConfirmed)
        assertEquals("1964", edition.fields.originalReleaseDate?.value)
        assertEquals("1998-05-01", edition.fields.editionDate?.value)
        assertEquals(listOf("CD"), edition.fields.formats?.value)
        assertEquals("Sono Cairo · SC 101", edition.fields.labelCatalogNumbers?.value?.first()?.formatted)
        assertEquals("0123456789012", edition.fields.barcode?.value)
        assertEquals("Work: Enta Omri · Composer: Mohammed Abdel Wahab", ArtistEditionHelpers.trackSubtitle("song-1", edition))
        assertNull(ArtistEditionHelpers.trackSubtitle("missing", edition))
    }

    @Test
    fun helpersValidateDiscogsIdsAndFormatProviders() {
        assertTrue(ArtistEditionHelpers.isValidDiscogsId("12345"))
        assertFalse(ArtistEditionHelpers.isValidDiscogsId("0123"))
        assertFalse(ArtistEditionHelpers.isValidDiscogsId("abc"))
        assertTrue(ArtistEditionHelpers.isRtlLanguage("ar"))
        assertFalse(ArtistEditionHelpers.isRtlLanguage("en"))
        assertEquals("Wikipedia", ArtistEditionHelpers.formatBioSource("wikidata"))
        assertEquals("Apple Music", ArtistEditionHelpers.formatBioSource("apple_music"))
        assertEquals("Reissue Label", ArtistEditionHelpers.formatContextCategory("label"))
        assertEquals("Encyclopedia", ArtistEditionHelpers.formatContextCategory("encyclopedia"))
        assertEquals("Database", ArtistEditionHelpers.formatContextCategory("database"))
        assertEquals("Press", ArtistEditionHelpers.formatContextCategory("editorial"))
        assertEquals("Fingerprint & ISRC", ArtistEditionHelpers.formatEvidenceLabel("acoustid_isrc"))

        val tabs = ArtistEditionHelpers.groupedContextLinkTabs(
            listOf(
                ArtistContextLink("the_quietus", "The Quietus", "editorial", "global", "https://thequietus.com/tag/miles-davis/", "Criticism."),
                ArtistContextLink("genius", "Genius", "database", "global", "https://genius.com/artists/Miles-Davis", "Lyrics."),
                ArtistContextLink("britannica", "Encyclopædia Britannica", "encyclopedia", "global", "https://www.britannica.com/biography/Miles-Davis", "Bio."),
                ArtistContextLink("radio_france", "Radio France", "archive", "global", "https://www.radiofrance.fr/personnes/miles-davis", "Broadcasts."),
                ArtistContextLink("broken", "Broken", "archive", "global", "", "Ignored."),
            ),
        )
        assertEquals(listOf("archive", "encyclopedia", "database", "editorial"), tabs.map { it.category })
        assertEquals(
            listOf("Archives & Broadcasts", "Encyclopedias", "Databases", "Criticism & Press"),
            tabs.map { it.title },
        )
        assertEquals(listOf("radio_france"), tabs[0].links.map { it.id })

        val rows = ArtistEditionHelpers.formatProviderIds(
            mapOf(
                "discogs" to listOf("12345"),
                "qid" to listOf("Q46909"),
                "mbid" to listOf("11111111-1111-4111-8111-111111111111"),
            ),
        )
        assertEquals(listOf("Wikidata", "MusicBrainz", "Discogs"), rows.map { it.label })
        assertEquals("https://www.wikidata.org/wiki/Q46909", rows[0].url)
    }
}
