package app.discair.ui.discover

import org.junit.Assert.assertEquals
import org.junit.Test

class RadioMixRulesTest {
    @Test fun theButtonNamesTheTypedTag() {
        assertEquals("Generate jazz mix", RadioMixRules.generateLabel(busy = false, artist = false, tag = " jazz "))
        assertEquals("Generate mix", RadioMixRules.generateLabel(busy = false, artist = false, tag = ""))
        assertEquals("Generate mix", RadioMixRules.generateLabel(busy = false, artist = false, tag = null))
        assertEquals("Generate mix", RadioMixRules.generateLabel(busy = false, artist = false, tag = "a".repeat(25)))
        assertEquals("Generating mix…", RadioMixRules.generateLabel(busy = true, artist = false, tag = "jazz"))
        assertEquals("Start Artist Radio", RadioMixRules.generateLabel(busy = false, artist = true, tag = null))
    }

    @Test fun theModesKeepTheServerValuesInOrderWithRisingBars() {
        assertEquals(listOf("easy", "medium", "hard"), RadioMixRules.modes.map { it.value })
        assertEquals(listOf(1, 2, 3), RadioMixRules.modes.map { it.level })
    }
}
