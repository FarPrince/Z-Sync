package de.kjell.zencompanion

import de.kjell.zencompanion.data.SearchEngine
import de.kjell.zencompanion.data.SiteSearch
import de.kjell.zencompanion.data.SiteSearches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteSearchTests {
    private val sites = SiteSearches.all(listOf(SearchEngine.DUCKDUCKGO, SearchEngine.GOOGLE))

    @Test
    fun aNameOrItsStartOffersTheSite() {
        assertEquals("YouTube", SiteSearches.offer("youtube", sites)?.name)
        assertEquals("YouTube", SiteSearches.offer("You", sites)?.name)
        assertEquals("GitHub", SiteSearches.offer(" git ", sites)?.name)
        assertEquals("Wikipedia", SiteSearches.offer("wiki", sites)?.name)
    }

    @Test
    fun aTypedAddressOffersItsSite() {
        assertEquals("Reddit", SiteSearches.offer("www.reddit.com", sites)?.name)
        assertEquals("GitHub", SiteSearches.offer("github.com", sites)?.name)
    }

    @Test
    fun installedEnginesAreOfferedToo() {
        assertEquals("Google", SiteSearches.offer("goo", sites)?.name)
        assertEquals("DuckDuckGo", SiteSearches.offer("ddg", sites)?.name)
    }

    @Test
    fun oneLetterTwoWordsAndStrangersOfferNothing() {
        assertNull(SiteSearches.offer("y", sites))
        assertNull(SiteSearches.offer("youtube cats", sites))
        assertNull(SiteSearches.offer("", sites))
        assertNull(SiteSearches.offer("zebra", sites))
    }

    @Test
    fun aKeywordAndASpaceStartsTheSearch() {
        val (site, rest) = SiteSearches.keywordPill("yt cats", sites)!!
        assertEquals("YouTube", site.name)
        assertEquals("cats", rest)
        assertEquals("", SiteSearches.keywordPill("gh ", sites)!!.second)
    }

    @Test
    fun aNameOrAKeywordAloneIsNotAPill() {
        assertNull(SiteSearches.keywordPill("yt", sites))
        assertNull(SiteSearches.keywordPill("github actions cache", sites))
        assertNull(SiteSearches.keywordPill("so what", sites))
    }

    @Test
    fun theQueryIsEncodedAndAnEmptyOneOpensTheFrontPage() {
        assertEquals("https://github.com/search?q=a%26b+c", SiteSearch.GITHUB.formatQuery(" a&b c "))
        assertEquals("https://www.youtube.com", SiteSearch.YOUTUBE.home)
    }

    @Test
    fun anEngineThatASiteAlreadyNamesIsNotListedTwice() {
        val twice = SiteSearches.all(listOf(SearchEngine("yt", "YouTube", "https://example.com/?q={query}", false)))
        assertEquals(1, twice.count { it.name == "YouTube" })
    }
}
