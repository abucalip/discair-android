package app.discair.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Step 0 of docs/archive/completed/ANDROID_ART_THEMES_PROPOSAL.md: every theme that exists today resolves to the layout and the shape it has always had,
 * so adding a layout (or letting BrutalShape hold fractions) changes no existing theme.
 */
class ExistingLayoutsTest {
    private val standard = setOf(
        "night", "sand", "paper", "mist", "sage", "blush", "amoled", "forest", "ocean", "ember", "graphite", "contrast",
    )
    private val layouts = mapOf(
        "softbrut" to Layout.CoverStack,
    ) + standard.associateWith { Layout.Standard }

    /** radius, outline, shadow */
    private val shapes = mapOf(
        "softbrut" to Triple(10f, 1.5f, 3f),
    )

    @Test fun everyExistingPaletteKeepsItsLayout() {
        val existing = Palettes.All.filter { it.id in layouts }
        assertEquals(layouts.size, existing.size)
        for (p in existing) assertEquals("${p.id} layout", layouts.getValue(p.id), p.layout)
    }

    @Test fun everyExistingPaletteKeepsItsShape() {
        for (p in Palettes.All.filter { it.id in layouts }) {
            val want = shapes[p.id]
            if (want == null) { assertNull("${p.id} is Classic", p.shape); continue }
            val s = assertNotNull(p.shape).let { p.shape!! }
            assertEquals("${p.id} shape", want, Triple(s.radius, s.outline, s.shadow))
        }
    }

    @Test fun brutalShapeHoldsFractionsAndWholeNumbers() {
        val soft = BrutalShape(10f, 1.5f, 3f)
        assertEquals(1.5f, soft.outline, 0f)
        val whole = BrutalShape(6, 2, 4)
        assertEquals(Triple(6f, 2f, 4f), Triple(whole.radius, whole.outline, whole.shadow))
    }
}
