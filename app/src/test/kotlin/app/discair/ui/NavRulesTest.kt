package app.discair.ui

import app.discair.ui.theme.Layout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavRulesTest {
    @Test fun theRailReplacesTheBottomNavigationFromSixHundredDp() {
        assertFalse(NavRules.railShown(599))
        assertTrue(NavRules.railShown(600))
        assertTrue(NavRules.railShown(839))
        assertTrue(NavRules.railShown(840))
    }

    @Test fun nonStandardBarsCarryDiscoverSoOnlyStandardKeepsItInTheTopBar() {
        assertTrue(NavRules.discoverInBar(Layout.CoverStack))
        assertFalse(NavRules.discoverInBar(Layout.Standard))
        assertTrue(NavRules.discoverInTopBar(Layout.Standard, rail = false))
        for (layout in Layout.values().filter { it != Layout.Standard }) {
            assertTrue(NavRules.discoverInBar(layout))
            assertFalse(NavRules.discoverInTopBar(layout, rail = false))
        }
    }

    @Test fun discoverLeavesTheTopBarOnTheRailBecauseTheRailHasIt() {
        for (layout in Layout.values()) assertFalse(NavRules.discoverInTopBar(layout, rail = true))
        assertFalse(NavRules.discoverInTopBar(Layout.CoverStack, rail = false))
    }

    @Test fun thePlayerButtonStaysInTheNavigationExceptWhereALayoutHasAMiniPlayer() {
        assertTrue(NavRules.playerButtonShown(Layout.Standard))
        for (layout in Layout.values().filter { it != Layout.Standard }) assertFalse(NavRules.playerButtonShown(layout))
    }

    @Test fun theFourDestinationsAreHomeDiscoverLibrarySearchInOrder() {
        assertEquals(listOf("Home", "Discover", "Library", "Search"), NavRules.destinations)
    }
}
