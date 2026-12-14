package de.kjell.zencompanion

import de.kjell.zencompanion.data.AddressEntry
import de.kjell.zencompanion.data.AddressKind
import de.kjell.zencompanion.data.AddressQuery
import de.kjell.zencompanion.data.AddressScope
import de.kjell.zencompanion.data.AddressSearch
import de.kjell.zencompanion.sync.BookmarkNode
import de.kjell.zencompanion.sync.BookmarkNodeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddressSourcesTests {
    private fun tab(title: String, url: String) = AddressEntry(AddressKind.OPEN_TAB, title, url)
    private fun zen(title: String, url: String) = AddressEntry(AddressKind.ZEN_TAB, title, url)
    private fun mark(title: String, url: String) = AddressEntry(AddressKind.BOOKMARK, title, url)

    @Test
    fun everyScopeAnswersToItsWordAndItsSymbol() {
        val expected = mapOf(
            "@bookmarks" to AddressScope.BOOKMARKS, "*" to AddressScope.BOOKMARKS,
            "@tabs" to AddressScope.TABS, "%" to AddressScope.TABS,
            "@history" to AddressScope.HISTORY, "^" to AddressScope.HISTORY,
            "@spaces" to AddressScope.SPACES, "`" to AddressScope.SPACES,
        )
        expected.forEach { (token, scope) ->
            assertEquals(token, AddressQuery(scope, "docs"), AddressQuery.parse("$token docs"))
            assertEquals(token, AddressQuery(scope, ""), AddressQuery.parse(token))
        }
        assertEquals(AddressScope.TABS, AddressQuery.parse("@TABS zen").scope)
    }

    @Test
    fun aScopeWordBecomesAPillOnlyOnceASpaceFollowsIt() {
        assertNull(AddressQuery.pill("*"))
        assertNull(AddressQuery.pill("@tabs"))
        assertNull(AddressQuery.pill("100% sure"))
        assertEquals(AddressQuery(AddressScope.BOOKMARKS, ""), AddressQuery.pill("* "))
        assertEquals(AddressQuery(AddressScope.TABS, "zen"), AddressQuery.pill("%  zen".replace("  ", " ")))
    }

    @Test
    fun aScopeIsOnlyTheFirstWordOnItsOwn() {
        listOf("100%", "*foo", "a > b", "> reload", "docs @tabs", "@tabsfoo", "what is ^2").forEach {
            assertNull(it, AddressQuery.parse(it).scope)
            assertEquals(it, it, AddressQuery.parse(it).text)
        }
    }

    @Test
    fun withoutAScopeTabsAndBookmarksJoinInTwoPerSource() {
        val entries = listOf(
            tab("Docs one", "https://docs.example/1"),
            tab("Docs two", "https://docs.example/2"),
            tab("Docs three", "https://docs.example/3"),
            zen("Docs zen", "https://docs.example/z"),
            mark("Docs mark", "https://docs.example/m"),
            AddressEntry(AddressKind.SPACE, "Docs space", command = "0"),
        )
        val found = AddressSearch.match(entries, AddressQuery.parse("docs"))
        assertEquals(
            listOf("Docs one", "Docs two", "Docs zen", "Docs mark"),
            found.map { it.title },
        )
    }

    @Test
    fun withoutAScopeOneLetterAndNoMatchFindNothing() {
        val entries = listOf(tab("Docs", "https://docs.example/"))
        assertEquals(emptyList<AddressEntry>(), AddressSearch.match(entries, AddressQuery.parse("d")))
        assertEquals(emptyList<AddressEntry>(), AddressSearch.match(entries, AddressQuery.parse("zzz")))
    }

    @Test
    fun aPageTheFirstSourceNamedIsNotListedAgain() {
        val entries = listOf(
            tab("Docs", "https://docs.example/"),
            mark("Docs bookmark", "https://docs.example/"),
        )
        val found = AddressSearch.match(entries, AddressQuery.parse("docs"))
        assertEquals(listOf(AddressKind.OPEN_TAB), found.map { it.kind })
    }

    @Test
    fun thePageThatIsOpenIsLeftOut() {
        val entries = listOf(tab("Docs", "https://docs.example/#top"), mark("Docs b", "https://docs.example/b"))
        val found = AddressSearch.match(entries, AddressQuery.parse("docs"), current = "https://docs.example/")
        assertEquals(listOf("Docs b"), found.map { it.title })
    }

    @Test
    fun aScopeListsOnlyItsKindsAndAllOfThemForEmptyText() {
        val entries = listOf(
            tab("One", "https://a.example/"),
            zen("Two", "https://b.example/"),
            mark("Three", "https://c.example/"),
        )
        assertEquals(listOf("One", "Two"), AddressSearch.match(entries, AddressQuery.parse("%")).map { it.title })
        assertEquals(listOf("Three"), AddressSearch.match(entries, AddressQuery.parse("@bookmarks")).map { it.title })
        assertEquals(listOf("Two"), AddressSearch.match(entries, AddressQuery.parse("% tw")).map { it.title })
    }

    @Test
    fun aScopeShowsMoreThanTwoRows() {
        val entries = (1..12).map { mark("Page $it", "https://e.example/$it") }
        assertEquals(AddressSearch.SCOPED_LIMIT, AddressSearch.match(entries, AddressQuery.parse("*")).size)
    }

    @Test
    fun bookmarksAreFoundInsideFolders() {
        val tree = listOf(
            BookmarkNode(
                id = "toolbar",
                kind = BookmarkNodeKind.FOLDER,
                title = "Toolbar",
                children = listOf(
                    BookmarkNode("f", BookmarkNodeKind.FOLDER, "Work", children = listOf(
                        BookmarkNode("b", BookmarkNodeKind.BOOKMARK, "Docs", "https://docs.example/"),
                    )),
                    BookmarkNode("s", BookmarkNodeKind.SEPARATOR, ""),
                ),
                isRoot = true,
            ),
        )
        assertEquals(
            listOf("Docs"),
            AddressSearch.bookmarkEntries(listOf(tree)).map { it.title },
        )
    }
}
