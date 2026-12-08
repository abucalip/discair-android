package app.discair.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkPageTest {
    @Test
    fun decodesWorkPageWithPoemAndMaqamInfo() {
        val json = """
        {
          "work": {
            "id": 42,
            "mbid": "work-mbid-1",
            "canonical_name": "Maqam Rast: Al-Atlal",
            "type": "work"
          },
          "poem": {
            "source": "ar_wikisource",
            "title": "الأطلال",
            "url": "https://ar.wikisource.org/wiki/%D8%A7%D9%84%D8%A3%D8%B7%D9%84%D8%A7%D9%84",
            "author": "إبراهيم ناجي",
            "categories": ["قصائد", "شعر عربي حديث"],
            "excerpt": "يا فؤادي لا تسل أين الهوى\nكان صرحا من خيال فهوى",
            "rights": "Public domain",
            "rights_url": "https://ar.wikisource.org/wiki/Wikisource:Public_domain"
          },
          "maqam_info": {
            "id": "rast",
            "name": "Maqām Rāst",
            "name_ar": "مقام راست",
            "source": "diarmaqar",
            "url": "https://diarmaqar.net/maqam/rast",
            "tuning_system": {
              "id": "cairocongresstuningcommittee_1932a",
              "name": "Cairo Congress 1932",
              "name_ar": "مؤتمر القاهرة ١٩٣٢"
            },
            "starting_note": "C4",
            "ascending_ajnas": [
              {"id": "jins_rast", "name": "Rāst", "name_ar": "راست", "degree": 1}
            ],
            "descending_ajnas": [
              {"id": "jins_nahawand", "name": "Nahāwand", "name_ar": "نهاوند", "degree": "5"}
            ],
            "citations": [
              {"source_id": "cairo1932", "page": "42", "url": "https://diarmaqar.net/sources/cairo1932"}
            ],
            "modulation_neighbors": [
              {"id": "suznak", "name": "Maqām Sūznāk", "name_ar": "مقام سوزناك"}
            ]
          },
          "aliases": [{"alias": "الأطلال", "kind": "primary"}],
          "summary": {"recordings": 5, "in_library": 2, "covers": 1},
          "written_by": [
            {
              "entity": {"id": 10, "mbid": "artist-1", "canonical_name": "Riad Al Sunbati", "type": "artist"},
              "relations": [{"role": "composer", "type": "composer"}]
            }
          ],
          "versions": [
            {
              "recording": {"id": 99, "mbid": "rec-1", "canonical_name": "Al-Atlal (Live)", "type": "recording"},
              "owned": true,
              "attributes": ["live"]
            }
          ]
        }
        """.trimIndent()

        val jsonCodec = Json { ignoreUnknownKeys = true }
        val page = jsonCodec.decodeFromString<WorkPage>(json)
        assertEquals("work-mbid-1", page.work.mbid)
        assertEquals("Maqam Rast: Al-Atlal", page.work.canonicalName)
        assertEquals("ar_wikisource", page.poem?.source)
        assertEquals("الأطلال", page.poem?.title)
        assertEquals("إبراهيم ناجي", page.poem?.author)
        assertEquals(listOf("قصائد", "شعر عربي حديث"), page.poem?.categories)
        assertEquals("Public domain", page.poem?.rights)
        assertEquals("rast", page.maqamInfo?.id)
        assertEquals("مقام راست", page.maqamInfo?.nameAr)
        assertEquals("Cairo Congress 1932", page.maqamInfo?.tuningSystem?.name)
        assertEquals("1", page.maqamInfo?.ascendingAjnas?.first()?.degreeText)
        assertEquals("5", page.maqamInfo?.descendingAjnas?.first()?.degreeText)
        assertEquals("Sūznāk", page.maqamInfo?.modulationNeighbors?.first()?.genreTag)
        assertEquals(WorkSummary(recordings = 5, inLibrary = 2, covers = 1), page.summary)
        assertEquals(1, page.writtenBy.size)
        assertEquals(1, page.versions.size)
        assertTrue(page.versions.first().owned)
    }

    @Test
    fun decodesMinimalWorkPageWithoutPoemOrMaqam() {
        val json = """
        {
          "work": {
            "mbid": "work-mbid-2",
            "canonical_name": "Untitled Study"
          }
        }
        """.trimIndent()

        val jsonCodec = Json { ignoreUnknownKeys = true }
        val page = jsonCodec.decodeFromString<WorkPage>(json)
        assertEquals("work-mbid-2", page.work.mbid)
        assertNull(page.poem)
        assertNull(page.maqamInfo)
        assertEquals(WorkSummary(), page.summary)
        assertTrue(page.writtenBy.isEmpty())
        assertTrue(page.versions.isEmpty())
    }
}
