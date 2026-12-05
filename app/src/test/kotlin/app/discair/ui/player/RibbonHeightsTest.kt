package app.discair.ui.player

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RibbonHeightsTest {
    @Test fun brickwallLimitedTrackKeepsVisibleContrastInsteadOfFlatRectangle() {
        val loud = FloatArray(40) { i ->
            when {
                i < 4 -> 0.25f
                i % 4 == 0 -> 1.0f
                else -> 0.88f
            }
        }
        val heights = ribbonHeights(loud)
        assertTrue("quiet intro should taper below loud body", heights[0] < heights[5])
        assertTrue("loud body should not be pinned near 1.0", heights[5] < 0.35f)
        assertTrue("peaks should stand out strongly above body", heights[4] > 0.9f)
    }

    @Test fun dynamicTrackPreservesMidRangeInsteadOfCrushingToZero() {
        val dynamic = FloatArray(20) { i ->
            when {
                i == 0 -> 0f
                i < 10 -> 0.45f
                i < 19 -> 0.75f
                else -> 1.0f
            }
        }
        val heights = ribbonHeights(dynamic)
        assertEquals(0f, heights[0], 0.0001f)
        assertTrue("quiet verse should remain visible", heights[5] >= 0.14f)
        assertTrue("chorus should be clearly taller than verse", heights[15] > heights[5] + 0.3f)
        assertEquals(1f, heights[19], 0.0001f)
    }

    @Test fun ribbonSamplesAveragesSlicesInsteadOfTakingMax() {
        val raw = floatArrayOf(0.4f, 0.4f, 0.4f, 1.0f, 0.9f, 0.9f, 0.9f, 1.0f)
        val sampled = ribbonSamples(raw, 2)
        assertArrayEquals(floatArrayOf(0.55f, 0.925f), sampled, 0.0001f)
    }

    @Test fun silentTrackStaysFlat() {
        assertArrayEquals(FloatArray(4), ribbonHeights(FloatArray(4)), 0f)
    }

    @Test fun uniformNonZeroTrackDoesNotProduceNaN() {
        val heights = ribbonHeights(floatArrayOf(0.8f, 0.8f, 0.8f, 0.8f))
        assertArrayEquals(floatArrayOf(1f, 1f, 1f, 1f), heights, 0.0001f)
    }
}
