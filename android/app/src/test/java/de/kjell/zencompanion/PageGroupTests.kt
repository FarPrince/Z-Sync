package de.kjell.zencompanion

import de.kjell.zencompanion.data.OpenPagesStore
import de.kjell.zencompanion.data.SpacesSyncCacheOps
import de.kjell.zencompanion.sync.ZenSpaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PageGroupTests {
    @get:Rule val folder = TemporaryFolder()

    private var clock = 1_000_000L
    private val exit = OpenPagesStore.PageExit(failed = false, pinnedHere = false, browsedAway = false)

    private fun store(dir: java.io.File = folder.root) =
        OpenPagesStore(dir, now = { clock }, recordClosedPage = { _, _, _, _ -> })

    private val a = "https://a.example/"
    private val b = "https://b.example/"
    private val c = "https://c.example/"

    @Test
    fun aGroupIsThePagesThatShareIt() {
        val pages = store()
        val first = pages.open(a)
        val second = pages.open(b)
        val group = pages.createGroup(first.id, "Trip", colorCount = 8)!!
        pages.addToGroup(second.id, group)

        assertEquals(listOf(first.id, second.id), pages.pagesIn(group.id).map { it.id })
        assertEquals(listOf(group), pages.groups())
    }

    @Test
    fun aNewGroupTakesAColorNoOtherGroupWears() {
        val pages = store()
        val first = pages.createGroup(pages.open(a).id, "One", colorCount = 8)!!
        val second = pages.createGroup(pages.open(b).id, "Two", colorCount = 8)!!
        assertEquals(0, first.colorIndex)
        assertEquals(1, second.colorIndex)
    }

    @Test
    fun renamingChangesEveryPage() {
        val pages = store()
        val first = pages.open(a)
        val second = pages.open(b)
        val group = pages.createGroup(first.id, "Trip", colorCount = 8)!!
        pages.addToGroup(second.id, group)

        pages.renameGroup(group.id, "  Rome  ")
        pages.renameGroup(group.id, "   ")

        assertEquals(listOf("Rome", "Rome"), pages.pagesIn(group.id).map { it.group?.name })
    }

    @Test
    fun aGroupGoesWithItsLastPage() {
        val pages = store()
        val first = pages.open(a)
        val second = pages.open(b)
        val group = pages.createGroup(first.id, "Trip", colorCount = 8)!!
        pages.addToGroup(second.id, group)

        pages.removeFromGroup(first.id)
        assertEquals(listOf(group), pages.groups())
        pages.close(second.id)
        assertTrue(pages.groups().isEmpty())
        assertNull(pages.page(first.id)?.group)
    }

    @Test
    fun ungroupingKeepsThePagesOpen() {
        val pages = store()
        val first = pages.open(a)
        val group = pages.createGroup(first.id, "Trip", colorCount = 8)!!
        pages.ungroup(group.id)

        assertEquals(1, pages.pages.value.size)
        assertTrue(pages.groups().isEmpty())
    }

    @Test
    fun theDeckKeepsAGroupTogetherAtItsNewestPage() {
        val pages = store()
        val first = pages.open(a)
        clock += 1
        val loose = pages.open(b)
        clock += 1
        val third = pages.open(c)
        val group = pages.createGroup(first.id, "Trip", colorCount = 8)!!
        pages.addToGroup(third.id, group)

        // Used oldest first: first, loose, third (on screen). The group sits at third.
        assertEquals(listOf(loose.id, first.id, third.id), pages.recencyOrder().map { it.id })
    }

    @Test
    fun aGroupSurvivesARestartOnItsKeptPages() {
        val pages = store()
        val first = pages.open(a)
        val second = pages.open(b)
        val group = pages.createGroup(first.id, "Trip", colorCount = 8)!!
        pages.addToGroup(second.id, group)
        pages.promote(first.id) { exit }
        pages.promote(second.id) { exit }
        pages.renameGroup(group.id, "Rome")

        val reopened = store().pages.value
        assertEquals(listOf("Rome", "Rome"), reopened.map { it.group?.name })
        assertEquals(1, reopened.mapNotNull { it.group?.id }.distinct().size)
    }

    @Test
    fun aPageFromBeforeGroupsStillLoads() {
        val raw = """[{"id":"a","url":"https://a.example/","title":"A","keptAt":1,"lastUsedAt":1}]"""
        assertNull(OpenPagesStore.decode(raw).single().group)
    }

    @Test
    fun onlyWebPagesOutsidePrivateBrowsingGoToZen() {
        val pages = store()
        val web = pages.open(a)
        val private = pages.open(b, privateProfile = "private-x")
        val blank = pages.open("")
        val group = pages.createGroup(web.id, "Trip", colorCount = 8)!!
        pages.addToGroup(private.id, group)
        pages.addToGroup(blank.id, group)

        assertEquals(listOf(web.id), pages.savablePagesIn(group.id).map { it.id })
    }

    @Test
    fun aNewFolderJoinsTheSpacesPinnedTabs() {
        val tab = ZenSpaces.ZenTab(id = "t1", url = a, title = "A")
        val space = ZenSpaces.ZenSpace(
            id = "s1", name = "Work", icon = null, containerGuid = null, theme = null,
            pinned = listOf(ZenSpaces.ZenItem.Tab(ZenSpaces.ZenTab(id = "old", url = b, title = "B"))),
        )
        val snapshot = ZenSpaces.ZenSnapshot(spaces = listOf(space), essentials = emptyMap(), fetchedAtMillis = 0L)
        val folder = ZenSpaces.ZenFolder(id = "f1", name = "Trip", icon = null, tabs = listOf(tab))

        val next = SpacesSyncCacheOps.insertFolder(snapshot, "s1", folder, fetchedAtMillis = 5L)

        assertEquals(listOf("old", "f1"), next.spaces.single().pinned.map { it.id })
        assertEquals(5L, next.fetchedAtMillis)
    }
}
