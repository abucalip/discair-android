package app.discair.ui.library

import app.discair.ui.discover.RadioMixRules
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PlaylistDetailAndMixTitleTest {

    private val sampleDate = LocalDate.of(2026, 12, 8)

    @Test
    fun `savedMixTitle formats genre tag with capitalized name and date`() {
        assertEquals(
            "Jazz Mix · Dec 8, 2026",
            RadioMixRules.savedMixTitle("discovery", "jazz", "Discovery Mix", sampleDate),
        )
        assertEquals(
            "Afrobeat Mix · Dec 8, 2026",
            RadioMixRules.savedMixTitle("discovery", "  afrobeat  ", null, sampleDate),
        )
    }

    @Test
    fun `savedMixTitle uses artist or server title with date when tag is absent`() {
        assertEquals(
            "Radiohead Radio · Dec 8, 2026",
            RadioMixRules.savedMixTitle("artist", null, "Radiohead Radio", sampleDate),
        )
        assertEquals(
            "Radiohead Radio · Dec 8, 2026",
            RadioMixRules.savedMixTitle("artist", null, "Radiohead Radio · Dec 8, 2026", sampleDate),
        )
    }

    @Test
    fun `savedMixTitle falls back to kind label when tag and server title are blank`() {
        assertEquals(
            "Artist Radio · Dec 8, 2026",
            RadioMixRules.savedMixTitle("artist", null, "  ", sampleDate),
        )
        assertEquals(
            "Discovery Mix · Dec 8, 2026",
            RadioMixRules.savedMixTitle("discovery", "", null, sampleDate),
        )
    }

    @Test
    fun `formatTrackDuration formats seconds as m_ss`() {
        assertEquals("", formatTrackDuration(0))
        assertEquals("", formatTrackDuration(-5))
        assertEquals("0:42", formatTrackDuration(42))
        assertEquals("1:05", formatTrackDuration(65))
        assertEquals("4:00", formatTrackDuration(240))
    }
}
