package de.kjell.zencompanion

import androidx.compose.ui.unit.dp
import de.kjell.zencompanion.ui.screens.ChromeSwipe
import de.kjell.zencompanion.ui.screens.collapsedBarHeight
import de.kjell.zencompanion.ui.screens.minimizedBarHeight
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The two numbers minimal mode turns on, without a screen: how tall the chrome
 * is, and which way a drag on it is going.
 */
class MinimalChromeTests {
    @Test
    fun theFullChromeIsOneRow() {
        // TopGap 8 + BarHeight 38 + RowGap 8: the buttons share the address row.
        assertEquals(54.dp, collapsedBarHeight(minimal = false))
    }

    @Test
    fun minimalChromeIsTheDockAndItsTopGap() {
        // The upper row and its gap are gone: TopGap 8 + PageDockSide 40 + RowGap 8.
        assertEquals(56.dp, collapsedBarHeight(minimal = true))
    }

    @Test
    fun theScrolledAwayBarKeepsAStripForItsPill() {
        // TopGap 8 + pill 28 + BetweenRows 5, sitting 2 lower than the dock would.
        assertEquals(39.dp, minimizedBarHeight())
    }

    private fun classify(dx: Float, dy: Float) = ChromeSwipe.classify(dx, dy)

    @Test
    fun aMostlySidewaysDragSwitchesThePage() {
        assertEquals(ChromeSwipe.Drag.Sideways, classify(dx = 120f, dy = 10f))
        assertEquals(ChromeSwipe.Drag.Sideways, classify(dx = -120f, dy = 10f))
        // A little up with a lot sideways is still a page switch.
        assertEquals(ChromeSwipe.Drag.Sideways, classify(dx = 120f, dy = -20f))
    }

    @Test
    fun aDiagonalDragIsNotASwitch() {
        assertEquals(ChromeSwipe.Drag.None, classify(dx = 10f, dy = 10f))
        assertEquals(ChromeSwipe.Drag.None, classify(dx = 40f, dy = 40f))
        // Downwards with nothing sideways: no pull either.
        assertEquals(ChromeSwipe.Drag.None, classify(dx = 10f, dy = 40f))
    }
}
