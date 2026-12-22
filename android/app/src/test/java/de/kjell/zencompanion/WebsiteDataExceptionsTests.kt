package de.kjell.zencompanion

import de.kjell.zencompanion.data.OpenPage
import de.kjell.zencompanion.data.OpenPagesStore
import de.kjell.zencompanion.data.WebsiteDataExceptions
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class WebsiteDataExceptionsTests {
    @Test
    fun normalizeReducesAnAddressToItsHost() {
        assertEquals("example.com", WebsiteDataExceptions.normalize(" https://www.Example.com:8080/a?b=1#c "))
        assertEquals("mail.example.com", WebsiteDataExceptions.normalize("mail.example.com"))
        assertNull(WebsiteDataExceptions.normalize("  "))
        assertNull(WebsiteDataExceptions.normalize("not a site"))
    }

    @Test
    fun anExceptionCoversItsSubdomainsOnly() {
        val kept = setOf("example.com")
        assertTrue(WebsiteDataExceptions.covers(kept, "example.com"))
        assertTrue(WebsiteDataExceptions.covers(kept, "www.example.com"))
        assertTrue(WebsiteDataExceptions.covers(kept, "mail.example.com"))
        assertFalse(WebsiteDataExceptions.covers(kept, "notexample.com"))
        assertFalse(WebsiteDataExceptions.covers(kept, "example.org"))
    }

    @Test
    fun littleTaraAndPrivatePagesStayOutOfTheSpaces() {
        val plain = OpenPage(id = "a", url = "https://a.test", title = "", lastUsedAt = 0)
        assertTrue(plain.syncsToSpace)
        assertFalse(plain.copy(littleTara = true).syncsToSpace)
        assertFalse(plain.copy(privateProfile = "private-x").syncsToSpace)
    }

    @Test
    fun littleTaraSurvivesARestart() {
        val page = OpenPage(id = "a", url = "https://a.test", title = "", keptAt = 1, lastUsedAt = 2, littleTara = true)
        val back = OpenPagesStore.decode(OpenPagesStore.encode(listOf(page)))
        assertTrue(back.single().littleTara)
    }
}
