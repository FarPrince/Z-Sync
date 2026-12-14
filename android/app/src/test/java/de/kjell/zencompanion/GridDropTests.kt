package de.kjell.zencompanion

import de.kjell.zencompanion.data.OpenPagesStore
import de.kjell.zencompanion.ui.screens.DropCell
import de.kjell.zencompanion.ui.screens.DropKind
import de.kjell.zencompanion.ui.screens.GridDrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GridDropTests {
    @get:Rule val folder = TemporaryFolder()

    private fun store() = OpenPagesStore(folder.root, recordClosedPage = { _, _, _, _ -> })

    private fun cell(id: String, left: Float) = DropCell(
        key = id, left = left, top = 0f, right = left + 100f, bottom = 100f,
        firstPageId = id, lastPageId = id, groupId = null, isTile = false,
    )

    @Test
    fun theMiddleJoinsAndTheSidesReorder() {
        val cells = listOf(cell("a", 0f), cell("b", 120f))
        assertEquals(DropKind.JOIN, GridDrop.resolve(50f, 50f, "x", cells, allowJoin = true)?.kind)
        assertEquals(DropKind.BEFORE, GridDrop.resolve(10f, 50f, "x", cells, allowJoin = true)?.kind)
        assertEquals(DropKind.AFTER, GridDrop.resolve(110f, 50f, "x", cells, allowJoin = true)?.kind)
        assertEquals("b", GridDrop.resolve(170f, 50f, "x", cells, allowJoin = true)?.cell?.key)
    }

    @Test
    fun withoutJoiningTheHalvesReorder() {
        val cells = listOf(cell("a", 0f))
        assertEquals(DropKind.BEFORE, GridDrop.resolve(40f, 50f, "x", cells, allowJoin = false)?.kind)
        assertEquals(DropKind.AFTER, GridDrop.resolve(60f, 50f, "x", cells, allowJoin = false)?.kind)
    }

    @Test
    fun theDraggedCellAndEmptySpaceAreNoTarget() {
        val cells = listOf(cell("a", 0f))
        assertNull(GridDrop.resolve(50f, 50f, "a", cells, allowJoin = true))
        assertNull(GridDrop.resolve(500f, 50f, "x", cells, allowJoin = true))
    }

    @Test
    fun reorderingPlacesAPageNextToAnother() {
        val pages = store()
        val a = pages.open("https://a.example/")
        val b = pages.open("https://b.example/")
        val c = pages.open("https://c.example/")

        pages.reorder(c.id, a.id, after = false)
        assertEquals(listOf(c.id, a.id, b.id), pages.pages.value.map { it.id })
        pages.reorder(c.id, b.id, after = true)
        assertEquals(listOf(a.id, b.id, c.id), pages.pages.value.map { it.id })
    }

    @Test
    fun droppingOnAPageStartsAGroupAndDroppingOnAGroupJoinsIt() {
        val pages = store()
        val a = pages.open("https://a.example/")
        val b = pages.open("https://b.example/")
        val c = pages.open("https://c.example/")

        pages.groupWith(b.id, a.id, "Group 1", colorCount = 8)
        val group = pages.page(a.id)!!.group!!
        assertEquals(group, pages.page(b.id)?.group)

        pages.groupWith(c.id, b.id, "Group 2", colorCount = 8)
        assertEquals(group, pages.page(c.id)?.group)
        assertEquals(1, pages.groups().size)
    }
}
