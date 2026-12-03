package app.discair.ui.player

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class RibbonHeightsTest {
    @Test fun emphasizesPeaksRelativeToTrackMaximum() {
        assertArrayEquals(
            floatArrayOf(0f, 0.0439805f, 0.228768f, 1f),
            ribbonHeights(floatArrayOf(0f, 0.4f, 0.45f, 0.5f)),
            0.00001f,
        )
    }

    @Test fun silentTrackStaysFlat() {
        assertArrayEquals(FloatArray(2), ribbonHeights(FloatArray(2)), 0f)
    }
}
