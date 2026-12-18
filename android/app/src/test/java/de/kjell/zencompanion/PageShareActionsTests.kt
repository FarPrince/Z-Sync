package de.kjell.zencompanion

import de.kjell.zencompanion.ui.share.LongScreenshot
import de.kjell.zencompanion.ui.share.QrCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageShareActionsTests {

    @Test
    fun aShortPageIsOneScreen() {
        assertEquals(listOf(0), LongScreenshot.offsets(contentHeight = 600, viewportHeight = 800))
    }

    @Test
    fun aLongPageIsTakenOneViewportAtATimeEndingAtTheBottom() {
        assertEquals(
            listOf(0, 800, 1600, 1700),
            LongScreenshot.offsets(contentHeight = 2500, viewportHeight = 800),
        )
    }

    @Test
    fun anExactMultipleDoesNotRepeatTheLastScreen() {
        assertEquals(
            listOf(0, 800),
            LongScreenshot.offsets(contentHeight = 1600, viewportHeight = 800),
        )
    }

    @Test
    fun aVeryLongPageIsCutAtTheLimit() {
        val offsets = LongScreenshot.offsets(contentHeight = 100_000, viewportHeight = 1000)
        assertEquals(LongScreenshot.MaxHeight - 1000, offsets.last())
    }

    @Test
    fun anEmptyPageHasNoScreens() {
        assertTrue(LongScreenshot.offsets(contentHeight = 0, viewportHeight = 800).isEmpty())
        assertTrue(LongScreenshot.offsets(contentHeight = 800, viewportHeight = 0).isEmpty())
    }

    @Test
    fun anAddressHasAQrCodeWithTheFinderSquares() {
        val code = QrCode.encode("https://example.com/page")
        assertNotNull(code)
        code!!
        // The three finder squares sit in the corners, dark at their corner.
        assertTrue(code[0, 0])
        assertTrue(code[code.size - 1, 0])
        assertTrue(code[0, code.size - 1])
    }

    @Test
    fun nothingToEncodeHasNoQrCode() {
        assertNull(QrCode.encode(""))
    }
}
