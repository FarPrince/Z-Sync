package de.kjell.zencompanion.ui.screens

import de.kjell.zencompanion.data.OpenPagesStore

/**
 * One cell of the grid as a page can be dropped on it: a single page, or a
 * group's tile, which stands for all its pages. Bounds are in one space.
 */
internal data class DropCell(
    val key: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    /** The cell's own page; for a tile, the group's first. */
    val firstPageId: String,
    /** The cell's own page; for a tile, the group's last. */
    val lastPageId: String,
    val groupId: String?,
    val isTile: Boolean,
)

internal enum class DropKind { BEFORE, AFTER, JOIN }

internal data class DropTarget(val cell: DropCell, val kind: DropKind)

/**
 * What dropping a dragged page at a point does, as in Chrome's grid: the
 * middle of a cell puts the page in a group with it, its left or right
 * quarter puts the page before or after it.
 */
internal object GridDrop {
    fun resolve(x: Float, y: Float, dragged: String, cells: List<DropCell>, allowJoin: Boolean): DropTarget? {
        val cell = cells.firstOrNull {
            it.firstPageId != dragged && x >= it.left && x <= it.right && y >= it.top && y <= it.bottom
        } ?: return null
        val fraction = (x - cell.left) / (cell.right - cell.left).coerceAtLeast(1f)
        val kind = when {
            allowJoin && fraction < 0.25f -> DropKind.BEFORE
            allowJoin && fraction > 0.75f -> DropKind.AFTER
            allowJoin -> DropKind.JOIN
            fraction < 0.5f -> DropKind.BEFORE
            else -> DropKind.AFTER
        }
        return DropTarget(cell, kind)
    }

    fun apply(store: OpenPagesStore, dragged: String, target: DropTarget, newGroupName: String, colorCount: Int) {
        val cell = target.cell
        when (target.kind) {
            DropKind.BEFORE -> store.reorder(dragged, cell.firstPageId, after = false)
            DropKind.AFTER -> store.reorder(dragged, cell.lastPageId, after = true)
            DropKind.JOIN -> if (cell.isTile) {
                store.groups().firstOrNull { it.id == cell.groupId }?.let { store.addToGroup(dragged, it) }
            } else {
                store.groupWith(dragged, cell.firstPageId, newGroupName, colorCount)
            }
        }
    }
}
