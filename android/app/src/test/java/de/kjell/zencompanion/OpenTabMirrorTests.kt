package de.kjell.zencompanion

import de.kjell.zencompanion.data.OpenPage
import de.kjell.zencompanion.sync.OpenTabMirror
import de.kjell.zencompanion.sync.OpenTabMirrorRemote
import de.kjell.zencompanion.sync.SyncError
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OpenTabMirrorTests {
    @get:Rule val folder = TemporaryFolder()

    private class FakeRemote : OpenTabMirrorRemote {
        val tabs = LinkedHashMap<String, Pair<String, String>>()
        val spaces = LinkedHashMap<String, String>()
        var failWith: Exception? = null
        var gone = mutableSetOf<String>()
        private var counter = 0

        override suspend fun add(url: String, title: String, spaceId: String): String {
            failWith?.let { throw it }
            val id = "tab-${++counter}"
            tabs[id] = url to title
            spaces[id] = spaceId
            return id
        }

        override suspend fun update(recordId: String, url: String, title: String) {
            failWith?.let { throw it }
            if (recordId in gone) throw SyncError.TargetMissing
            tabs[recordId] = url to title
        }

        override suspend fun delete(recordId: String) {
            failWith?.let { throw it }
            tabs.remove(recordId)
        }
    }

    private fun page(id: String, url: String, title: String = "T $id", configure: (OpenPage) -> OpenPage = { it }) =
        configure(OpenPage(id = id, url = url, title = title, lastUsedAt = 1L))

    private fun mirror(file: java.io.File = folder.root.resolve("mirror.json")) = OpenTabMirror(file)

    private fun run(m: OpenTabMirror, remote: OpenTabMirrorRemote, vararg pages: OpenPage, space: String? = "s1") =
        runBlocking { m.sync(pages.toList(), remote) { space } }

    @Test
    fun anOpenedPageBecomesANormalTabInTheSpace() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        val outcome = run(m, remote, page("a", "https://a.example/"))
        assertEquals(OpenTabMirror.Outcome.DONE, outcome)
        assertEquals("https://a.example/" to "T a", remote.tabs["tab-1"])
        assertEquals("s1", remote.spaces["tab-1"])
    }

    @Test
    fun theTabFollowsThePageAndGoesWhenItCloses() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        run(m, remote, page("a", "https://a.example/"))
        run(m, remote, page("a", "https://b.example/", "B"))
        assertEquals("https://b.example/" to "B", remote.tabs["tab-1"])
        run(m, remote)
        assertTrue(remote.tabs.isEmpty())
        assertNull(m.entry("a"))
    }

    @Test
    fun nothingChangedWritesNothing() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        run(m, remote, page("a", "https://a.example/"))
        remote.failWith = IllegalStateException("must not be called")
        assertEquals(OpenTabMirror.Outcome.DONE, run(m, remote, page("a", "https://a.example/")))
    }

    @Test
    fun pagesOpenBeforeTheSwitchStayOnThePhone() {
        val m = mirror().also { it.enable(listOf("old")) }
        val remote = FakeRemote()
        run(m, remote, page("old", "https://old.example/"), page("new", "https://new.example/"))
        assertEquals(1, remote.tabs.size)
        assertEquals("https://new.example/", remote.tabs.values.single().first)
    }

    @Test
    fun privateLittleTaraSpaceOwnedPinnedAndNonWebPagesAreSkipped() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        run(
            m, remote,
            page("p", "https://p.example/") { it.copy(privateProfile = "x") },
            page("l", "https://l.example/") { it.copy(littleTara = true) },
            page("s", "https://s.example/") { it.copy(openedFromSpace = true) },
            page("n", "https://n.example/") { it.copy(pinnedUrl = "https://n.example/") },
            page("f", "file:///a"),
            page("e", ""),
        )
        assertTrue(remote.tabs.isEmpty())
    }

    @Test
    fun aPageThatIsPinnedTakesItsMirroredTabAway() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        run(m, remote, page("a", "https://a.example/"))
        run(m, remote, page("a", "https://a.example/") { it.copy(pinnedUrl = "https://a.example/") })
        assertTrue(remote.tabs.isEmpty())
    }

    @Test
    fun aTabClosedInZenIsNotBroughtBack() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        run(m, remote, page("a", "https://a.example/"))
        remote.gone += "tab-1"
        run(m, remote, page("a", "https://b.example/"))
        run(m, remote, page("a", "https://c.example/"))
        assertEquals(1, remote.tabs.size)
        assertEquals("https://a.example/", remote.tabs["tab-1"]?.first)
    }

    @Test
    fun aFailedWriteAsksForARetryAndKeepsTheTabOnTheNextPass() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        remote.failWith = SyncError.Network("offline")
        assertEquals(OpenTabMirror.Outcome.RETRY, run(m, remote, page("a", "https://a.example/")))
        remote.failWith = null
        assertEquals(OpenTabMirror.Outcome.DONE, run(m, remote, page("a", "https://a.example/")))
        assertEquals(1, remote.tabs.size)
    }

    @Test
    fun zenWithoutNormalTabsStopsTheMirror() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        remote.failWith = SyncError.NormalTabsUnavailable
        assertEquals(OpenTabMirror.Outcome.UNAVAILABLE, run(m, remote, page("a", "https://a.example/")))
        assertTrue(remote.tabs.isEmpty())
    }

    @Test
    fun withoutASpaceNothingIsWritten() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        run(m, remote, page("a", "https://a.example/"), space = null)
        assertTrue(remote.tabs.isEmpty())
    }

    @Test
    fun theMirrorDoesNothingUntilItIsEnabledAndLeavesTabsWhenDisabled() {
        val m = mirror()
        val remote = FakeRemote()
        run(m, remote, page("a", "https://a.example/"))
        assertTrue(remote.tabs.isEmpty())
        m.enable(emptyList())
        run(m, remote, page("a", "https://a.example/"))
        m.disable()
        assertFalse(m.isActive)
        assertEquals(1, remote.tabs.size)
        run(m, remote)
        assertEquals(1, remote.tabs.size)
    }

    @Test
    fun theMirrorKeepsItsTabsAcrossARestart() {
        val file = folder.root.resolve("mirror.json")
        val first = mirror(file).also { it.enable(listOf("old")) }
        val remote = FakeRemote()
        run(first, remote, page("a", "https://a.example/"), page("old", "https://old.example/"))

        val second = mirror(file)
        assertTrue(second.isActive)
        run(second, remote, page("a", "https://a.example/"), page("old", "https://old.example/"))
        assertEquals(1, remote.tabs.size)
        run(second, remote)
        assertTrue(remote.tabs.isEmpty())
    }

    @Test
    fun aTabJoinsTheSpaceThePageOpenedIn() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        m.noteSeen(listOf("a")) { "s1" }
        // The reader has swiped to another space before the write comes.
        m.noteSeen(listOf("a")) { "s2" }
        run(m, remote, page("a", "https://a.example/"), space = "s2")
        assertEquals("s1", remote.spaces["tab-1"])
    }

    @Test
    fun theSpaceAPageOpenedInSurvivesARestart() {
        val file = folder.root.resolve("mirror.json")
        mirror(file).also { it.enable(emptyList()); it.noteSeen(listOf("a")) { "s1" } }
        val remote = FakeRemote()
        run(mirror(file), remote, page("a", "https://a.example/"), space = "s2")
        assertEquals("s1", remote.spaces["tab-1"])
    }

    @Test
    fun theSpaceIsTheLastOneInUseOrTheFirst() {
        assertEquals("b", OpenTabMirror.spaceFor("b", listOf("a", "b")))
        assertEquals("a", OpenTabMirror.spaceFor("gone", listOf("a", "b")))
        assertEquals("a", OpenTabMirror.spaceFor(null, listOf("a", "b")))
        assertNull(OpenTabMirror.spaceFor("a", emptyList()))
    }

    @Test
    fun aPageRecordedSpaceBeatsTheOneOnScreen() {
        val m = mirror().also { it.enable(emptyList()) }
        val remote = FakeRemote()
        m.noteSeen(listOf("a", "b"), spaceOf = { id -> if (id == "a") "s2" else null }) { "s1" }
        run(m, remote, page("a", "https://a.example/"), page("b", "https://b.example/"))
        assertEquals(listOf("s2", "s1"), remote.spaces.values.toList())
    }
}
