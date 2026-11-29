package app.discair.ui

import app.discair.ui.theme.Layout

/**
 * Pure rules for where the four destinations (Home, Discover, Library, Search) and the now-playing button sit in each layout
 * (docs/design/redesign section 7.1), apart from the drawing so they are unit-tested.
 */
object NavRules {
    /** The four destinations, in the order every layout draws them. Search opens a sheet; the other three are pages. */
    val destinations: List<String> = listOf("Home", "Discover", "Library", "Search")

    /** Width class: from this many dp the bottom navigation becomes a navigation rail. */
    const val RAIL_MIN_DP = 600

    fun railShown(widthDp: Int): Boolean = widthDp >= RAIL_MIN_DP

    /** Every non-standard layout carries all four destinations in its bar. Standard keeps Discover in the top bar. */
    fun discoverInBar(layout: Layout): Boolean = layout != Layout.Standard

    /** Discover sits in the top bar where the bar and the rail do not already carry it. */
    fun discoverInTopBar(layout: Layout, rail: Boolean): Boolean = !rail && !discoverInBar(layout)

    /**
     * The now-playing button stays in the navigation where the layout has no mini player. Standard has no mini player;
     * Cover Stack, Flow, Gallery, Index and Bento have a mini player above the bar.
     */
    fun playerButtonShown(layout: Layout): Boolean = layout == Layout.Standard
}
