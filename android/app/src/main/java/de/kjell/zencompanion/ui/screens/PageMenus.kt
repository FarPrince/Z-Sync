package de.kjell.zencompanion.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.view.RoundedCorner
import androidx.annotation.StringRes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.zIndex
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Shape
import kotlinx.coroutines.isActive
import de.kjell.zencompanion.R
import de.kjell.zencompanion.data.BookmarksSaving
import de.kjell.zencompanion.data.OpenPage
import de.kjell.zencompanion.data.OpenPagesStore
import de.kjell.zencompanion.data.PageGroup
import de.kjell.zencompanion.data.SaveKind
import de.kjell.zencompanion.sync.ZenSpaces
import de.kjell.zencompanion.ui.browser.BrowserPages
import de.kjell.zencompanion.ui.browser.PageSession
import de.kjell.zencompanion.ui.browser.PrivateTabLock
import de.kjell.zencompanion.ui.components.Favicon
import de.kjell.zencompanion.ui.components.PinDestination
import de.kjell.zencompanion.ui.components.PinDestinationModel
import de.kjell.zencompanion.ui.components.ZenIconView
import de.kjell.zencompanion.ui.motion.DragValue
import de.kjell.zencompanion.ui.motion.rememberReducedMotion
import de.kjell.zencompanion.ui.motion.springStiffness
import de.kjell.zencompanion.ui.sendtab.SendToDeviceMenu
import de.kjell.zencompanion.ui.theme.LocalZenColors
import de.kjell.zencompanion.ui.theme.NebelwaldBackground
import de.kjell.zencompanion.ui.theme.PrivateInk
import de.kjell.zencompanion.ui.theme.PrivatePageDark
import de.kjell.zencompanion.ui.theme.ZenMenu
import de.kjell.zencompanion.ui.theme.ZenMenuGroup
import de.kjell.zencompanion.ui.theme.ZenMenuGroupGap
import de.kjell.zencompanion.ui.theme.ZenMenuItem
import de.kjell.zencompanion.ui.theme.zenMenuItemColors
import de.kjell.zencompanion.util.Haptics
import de.kjell.zencompanion.util.PageTitle
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** A tapped card growing back into its page, and the deck parting around it. */
internal val DeckOpenSpring = spring<Float>(stiffness = 220f, visibilityThreshold = 0.002f)

/**
 * Where the iPhone's app switcher puts its cards, as one pure calculation, so
 * the page can land exactly on its card without measuring anything (port of
 * iOS `PageDeckGeometry`). A card is the page alone: below the status bar and
 * down to where the bar starts. The
 * focused card sits right of the middle; each card further right lies on top
 * and runs away quickly, each further left tucks in behind.
 */
internal class PageDeckGeometry(
    val screen: Size,
    val count: Int,
    /** The strip under the page, behind the bar: no part of a card. */
    private val bottomBand: Float,
    /** The status bar's strip above the page: no part of a card either. */
    private val topBand: Float = 0f,
    /** Pixels per dp, for the room kept clear around the focused card. */
    density: Float = 1f,
) {
    private val pageHeight = max(0f, screen.height - bottomBand - topBand)
    private val headerReserve = HeaderReserveDp * density
    private val dockReserve = DockReserveDp * density

    /**
     * The largest scale at which the card still fits between its name and the
     * overview's buttons. Only a short screen needs it: a phone held sideways,
     * where the usual scale ran the card under the buttons.
     */
    private val fitScale =
        if (pageHeight > 0f) max(0.3f, (screen.height - headerReserve - dockReserve) / pageHeight) else FocusScale
    private val focusScale = min(FocusScale, fitScale)

    /**
     * The usual place while the card clears its name and the buttons there,
     * otherwise the middle of the room between them. A short window can need
     * the move before the card has to shrink.
     */
    private val middleY: Float = run {
        val usual = screen.height * Middle
        val half = pageHeight * focusScale / 2f
        val clears = usual - half >= headerReserve && usual + half <= screen.height - dockReserve
        if (clears) usual else (headerReserve + screen.height - dockReserve) / 2f
    }

    val cardSize = Size(screen.width * focusScale, pageHeight * focusScale)

    /**
     * How far a card is lifted before it leaves without a flick: iOS takes
     * 22 % of a card's height (`OpenPagesOverview.swift`, `releaseLift`). Its
     * card runs from under the status bar to the screen's bottom edge, while
     * this deck's stops above the bar; 22 % of that shorter card is a shorter
     * lift, and a slow drag iOS drops back would close a tab here. So the
     * distance is the one iOS would ask for on this screen.
     */
    val throwDistance: Float = max(0f, screen.height - topBand) * focusScale * LiftThrowShare

    /** Where a page sits at full size. */
    val pageFrame = Rect(0f, topBand, screen.width, topBand + pageHeight)

    /** [cards] is fractional while one leaves, so the deck's end moves with it. */
    fun frame(index: Float, focus: Float, cards: Float = count.toFloat()): Rect {
        val offset = index - focus
        val scale = focusScale + ScaleStep * offset.coerceIn(-4f, 2f)
        val width = screen.width * scale
        val height = pageHeight * scale
        val left = screen.width * left(min(3f, offset)) + endShift(focus, cards)
        val top = middleY - height / 2
        return Rect(left, top, left + width, top + height)
    }

    /** With nothing on top of it the last card moves to the true middle. */
    private fun endShift(focus: Float, cards: Float): Float {
        val last = max(0f, cards - 1f)
        val near = (1f - (last - focus)).coerceIn(0f, 1f)
        val eased = near * near * (3f - 2f * near)
        val centered = (screen.width - cardSize.width) / 2f
        return (centered - screen.width * RestingLeft) * eased
    }

    private fun left(offset: Float): Float = if (offset < 0f) {
        RestingLeft + BehindSpread * (BehindGrowth.pow(offset) - 1f)
    } else {
        RestingLeft + AheadSpread * (AheadGrowth.pow(offset) - 1f)
    }

    companion object {
        const val FocusScale = 0.6875f
        private const val ScaleStep = 0.0105f
        private const val RestingLeft = 0.29f
        private const val BehindSpread = 0.369f
        private const val BehindGrowth = 2.39f
        private const val AheadSpread = 0.3876f
        private const val AheadGrowth = 2.29f
        /** A little below the screen's middle: a card is the page alone, shorter than the screen. */
        private const val Middle = 0.52f
        /** Kept clear above the focused card for its icon and name. */
        private const val HeaderReserveDp = 44f
        /** Kept clear below it for the overview's buttons. */
        private const val DockReserveDp = 100f
        /** The share of a card's height iOS makes a lift leave without a flick. */
        private const val LiftThrowShare = 0.22f
    }
}

/** How round this display's corners are, where the system says. */
@Composable
internal fun rememberDisplayCornerPx(): Float {
    val view = LocalView.current
    return remember(view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat() ?: 0f
        } else {
            0f
        }
    }
}

/**
 * Gentler than the display's own curve scaled down with the card: a page's
 * header sits right in the top corners and would be cut off.
 */
@Composable
internal fun rememberDeckCardCornerPx(): Float {
    val display = rememberDisplayCornerPx()
    val least = with(LocalDensity.current) { 14.dp.toPx() }
    return max(least, display * PageDeckGeometry.FocusScale * CardCornerShare)
}

private const val CardCornerShare = 0.8f

/** A card's name, the same in the deck and in the grid. */
@Composable
internal fun cardTitle(page: OpenPage): String = when {
        // A private page keeps its site to itself: one name for all of them.
        page.isPrivate -> stringResource(R.string.kept_private_tab)
        page.url.isEmpty() -> stringResource(R.string.kept_new_page)
        else -> PageTitle.headline(page.title, page.url)
    }

/**
 * A private page in the overview, and on its way there: no picture of the
 * site, only the private page's dark surface, its eyes and its name, in the
 * system's own white.
 */
@Composable
internal fun PrivatePageCover(
    modifier: Modifier = Modifier,
    /** Around the part a card shows: the flying page centers its eyes where the card will. */
    contentPadding: PaddingValues = PaddingValues(),
    /** A locked page: the button below the name that brings up the prompt. */
    onUnlock: (() -> Unit)? = null,
) {
    // Laid out at a card's size and only scaled to the size it is shown at, so
    // the name does not shift as the card takes over from the flying page.
    BoxWithConstraints(
        modifier.fillMaxSize().background(PrivatePageDark).padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        val factor = maxWidth / PrivateCoverCardWidth
        Column(
            modifier = Modifier.graphicsLayer {
                scaleX = factor
                scaleY = factor
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_incognito),
                contentDescription = null,
                tint = PrivateInk,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.browser_incognito),
                style = MaterialTheme.typography.titleMedium,
                color = PrivateInk,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (onUnlock != null) {
            // Below the eyes and name, which keep the card's place.
            TextButton(
                onClick = onUnlock,
                modifier = Modifier.offset(y = 39.dp * factor + 40.dp),
                colors = ButtonDefaults.textButtonColors(
                    containerColor = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White,
                ),
            ) {
                Text(
                    text = stringResource(R.string.private_lock_unlock),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

/** A focused card's width on a phone, where the cover's sizes are drawn at. */
private val PrivateCoverCardWidth = 276.dp

/** The colors a group can wear, in the order new groups take them. */
private val GroupColors = listOf(
    Color(0xFF4F8EF7),
    Color(0xFFF2994A),
    Color(0xFF34A853),
    Color(0xFFE5484D),
    Color(0xFF9B6BF2),
    Color(0xFF14B8A6),
    Color(0xFFE255A1),
    Color(0xFFD4A017),
)

internal fun groupColor(group: PageGroup): Color = GroupColors[group.colorIndex.mod(GroupColors.size)]

/** The group's color and name, small, beside a card's own name. */
@Composable
internal fun GroupChip(group: PageGroup, modifier: Modifier = Modifier) {
    val zen = LocalZenColors.current
    val color = groupColor(group)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.2f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = group.name,
            style = MaterialTheme.typography.labelSmall,
            color = zen.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = GroupChipMaxWidth),
        )
    }
}

/** How much of a card's name row a group's name may take. */
private val GroupChipMaxWidth = 80.dp

private enum class GroupRow { ADD, REMOVE, RENAME, SAVE, UNGROUP }

/**
 * One card per space: the space first, then its folders. The indent sits in
 * the label, so every row's highlight spans the card.
 */
@Composable
private fun PinDestinationItems(
    spaces: List<ZenSpaces.ZenSpace>,
    pinsIntoFolders: Boolean,
    onPin: (PinDestination) -> Unit,
) {
    spaces.forEachIndexed { spaceIndex, space ->
        val folders = if (pinsIntoFolders) PinDestinationModel.folderEntries(space) else emptyList()
        if (spaceIndex > 0) ZenMenuGroupGap()
        ZenMenuGroup(index = spaceIndex, count = spaces.size) {
            ZenMenuItem(
                text = { Text(space.name.ifEmpty { stringResource(R.string.share_workspace) }) },
                onClick = { onPin(PinDestination(spaceId = space.id)) },
                index = 0,
                count = folders.size + 1,
                leadingIcon = space.icon?.takeIf { it.isNotEmpty() }?.let { icon ->
                    { ZenIconView(icon = icon, size = 18.dp) }
                },
            )
            folders.forEachIndexed { index, folder ->
                ZenMenuItem(
                    text = {
                        Text(
                            text = "\u2003".repeat(folder.depth) +
                                folder.name.ifEmpty { stringResource(R.string.tabs_folder) },
                        )
                    },
                    onClick = {
                        onPin(PinDestination(spaceId = space.id, folderId = folder.folderId))
                    },
                    index = index + 1,
                    count = folders.size + 1,
                    leadingIcon = {
                        Image(
                            painter = painterResource(R.drawable.ic_folder),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}

/** A web page that is not private: the bookmark sheet takes it. */
internal fun OpenPage.canBookmark(): Boolean = !isPrivate && SendToDeviceMenu.isWebAddress(url)

private enum class MenuList { MAIN, PIN, ADD_TO_GROUP, SAVE_GROUP }

@Composable
private fun RenameGroupDialog(
    group: PageGroup,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(group.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kept_group_rename_title)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(draft) },
                enabled = draft.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.tabs_rename))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
internal fun PageCardMenu(
    expanded: Boolean,
    page: OpenPage,
    store: OpenPagesStore,
    spaces: List<ZenSpaces.ZenSpace>,
    canPin: Boolean,
    pinsIntoFolders: Boolean,
    onDismiss: () -> Unit,
    onPin: (PinDestination) -> Unit,
    onSaveGroup: (PageGroup, ZenSpaces.ZenSpace) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onBookmark: () -> Unit,
    /** Starts picking cards; null where the layout cannot (the deck). */
    onSelect: (() -> Unit)?,
    onClose: () -> Unit,
) {
    var list by remember(expanded) { mutableStateOf(MenuList.MAIN) }
    var renaming by remember { mutableStateOf(false) }
    val group = page.group
    if (renaming && group != null) {
        RenameGroupDialog(
            group = group,
            onDismiss = { renaming = false },
            onConfirm = {
                renaming = false
                store.renameGroup(group.id, it)
            },
        )
    }
    val lock by PrivateTabLock.state.collectAsState()
    // A locked private card keeps its page under the cover: no sheet for it.
    // (A popup's lock is its opener's; asking by the page's own id errs on hiding.)
    val locked = page.privateProfile != null && lock.isLocked(page.id)
    ZenMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (list == MenuList.PIN) {
            PinDestinationItems(spaces, pinsIntoFolders, onPin)
            return@ZenMenu
        }
        if (list == MenuList.ADD_TO_GROUP) {
            // A new group first, then the others: the page's own group is where it is.
            val others = store.groups().filter { it.id != group?.id }
            val count = others.size + 1
            val newName = stringResource(R.string.kept_group_default_name, store.groups().size + 1)
            ZenMenuGroup(index = 0, count = 1) {
                ZenMenuItem(
                    text = { Text(stringResource(R.string.kept_group_new)) },
                    onClick = {
                        onDismiss()
                        store.createGroup(page.id, newName, GroupColors.size)
                    },
                    index = 0,
                    count = count,
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                )
                others.forEachIndexed { index, other ->
                    ZenMenuItem(
                        text = { Text(other.name) },
                        onClick = {
                            onDismiss()
                            store.addToGroup(page.id, other)
                        },
                        index = index + 1,
                        count = count,
                        leadingIcon = {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(groupColor(other)),
                            )
                        },
                    )
                }
            }
            return@ZenMenu
        }
        if (list == MenuList.SAVE_GROUP && group != null) {
            // Only a space: the group becomes one new folder at its top.
            ZenMenuGroup(index = 0, count = 1) {
                spaces.forEachIndexed { index, space ->
                    ZenMenuItem(
                        text = { Text(space.name) },
                        onClick = {
                            onDismiss()
                            onSaveGroup(group, space)
                        },
                        index = index,
                        count = spaces.size,
                    )
                }
            }
            return@ZenMenu
        }
        val hasUrl = page.url.isNotEmpty()
        val showsPin = hasUrl && canPin
        // A private page keeps off the account's lists: no bookmark.
        val showsBookmark = page.canBookmark() && !locked
        val showsSelect = onSelect != null
        val actionCount = listOf(showsPin, showsBookmark, hasUrl, hasUrl, showsSelect).count { it }
        val groupRows = buildList {
            add(GroupRow.ADD)
            if (group != null) {
                add(GroupRow.REMOVE)
                add(GroupRow.RENAME)
                if (canPin && spaces.isNotEmpty()) add(GroupRow.SAVE)
                add(GroupRow.UNGROUP)
            }
        }
        val groupCount = (if (actionCount > 0) 1 else 0) + 2
        val groupIndex = if (actionCount > 0) 1 else 0
        if (actionCount > 0) {
            var next = 0
            ZenMenuGroup(index = 0, count = groupCount) {
                if (showsPin) {
                    ZenMenuItem(
                        text = { Text(stringResource(R.string.kept_pin_to_space)) },
                        onClick = { list = MenuList.PIN },
                        index = next++,
                        count = actionCount,
                        enabled = spaces.isNotEmpty(),
                        leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                            )
                        },
                    )
                }
                if (showsBookmark) {
                    ZenMenuItem(
                        text = { Text(stringResource(R.string.bookmark_add_to)) },
                        onClick = onBookmark,
                        index = next++,
                        count = actionCount,
                        leadingIcon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = null) },
                    )
                }
                if (hasUrl) {
                    ZenMenuItem(
                        text = { Text(stringResource(R.string.kept_copy_link)) },
                        onClick = onCopy,
                        index = next++,
                        count = actionCount,
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    )
                    ZenMenuItem(
                        text = { Text(stringResource(R.string.browser_share)) },
                        onClick = onShare,
                        index = next++,
                        count = actionCount,
                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    )
                }
                if (onSelect != null) {
                    ZenMenuItem(
                        text = { Text(stringResource(R.string.kept_select_tab)) },
                        onClick = onSelect,
                        index = next++,
                        count = actionCount,
                        leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
                    )
                }
            }
            ZenMenuGroupGap()
        }
        ZenMenuGroup(index = groupIndex, count = groupCount) {
            groupRows.forEachIndexed { index, row ->
                val arrow: @Composable () -> Unit = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                    )
                }
                when (row) {
                    GroupRow.ADD -> ZenMenuItem(
                        text = { Text(stringResource(R.string.kept_group_add)) },
                        onClick = { list = MenuList.ADD_TO_GROUP },
                        index = index,
                        count = groupRows.size,
                        leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        trailingContent = arrow,
                    )
                    GroupRow.REMOVE -> ZenMenuItem(
                        text = { Text(stringResource(R.string.kept_group_remove)) },
                        onClick = {
                            onDismiss()
                            store.removeFromGroup(page.id)
                        },
                        index = index,
                        count = groupRows.size,
                        leadingIcon = { Icon(Icons.Outlined.Remove, contentDescription = null) },
                    )
                    GroupRow.RENAME -> ZenMenuItem(
                        text = { Text(stringResource(R.string.kept_group_rename)) },
                        onClick = {
                            onDismiss()
                            renaming = true
                        },
                        index = index,
                        count = groupRows.size,
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    )
                    GroupRow.SAVE -> ZenMenuItem(
                        text = { Text(stringResource(R.string.kept_group_save)) },
                        onClick = { list = MenuList.SAVE_GROUP },
                        index = index,
                        count = groupRows.size,
                        leadingIcon = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                        trailingContent = arrow,
                    )
                    GroupRow.UNGROUP -> ZenMenuItem(
                        text = { Text(stringResource(R.string.kept_group_ungroup)) },
                        onClick = {
                            onDismiss()
                            group?.let { store.ungroup(it.id) }
                        },
                        index = index,
                        count = groupRows.size,
                        leadingIcon = { Icon(Icons.Outlined.LinkOff, contentDescription = null) },
                    )
                }
            }
        }
        ZenMenuGroupGap()
        ZenMenuGroup(index = groupCount - 1, count = groupCount) {
            ZenMenuItem(
                text = {
                    Text(
                        stringResource(R.string.kept_close_page),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = onClose,
                index = 0,
                count = 1,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                colors = zenMenuItemColors(
                    textColor = MaterialTheme.colorScheme.error,
                    iconColor = MaterialTheme.colorScheme.error,
                ),
            )
        }
    }
}

/**
 * Long press on a link with link previews off: the link's own actions in a
 * dialog, the plain menu the preview card stands in for. An image the link
 * wraps adds its own actions under the link's, in the same dialog.
 */
@Composable
internal fun LinkMenu(
    menu: BrowserHitMenu,
    /** Another app claims the link, so the menu offers it. */
    canOpenInApp: Boolean,
    onOpenInApp: () -> Unit,
    onOpenInNewPage: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    /** What following the link is called here: a new page, or the same one. */
    @StringRes openLabelRes: Int = R.string.browser_open_in_new_tab,
    /** The image under the finger: its actions come below the link's. */
    saveImage: Boolean = menu.canSaveImage,
    onSaveImage: () -> Unit = {},
    onOpenImageInNewPage: () -> Unit = {},
    onCopyImage: () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(menu.title, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                val linkActionCount = if (canOpenInApp) 3 else 2
                var linkActionIndex = 0
                ZenMenuGroup(index = 0, count = if (menu.hasImageActions) 2 else 1) {
                    ZenMenuItem(
                        text = { Text(stringResource(openLabelRes)) },
                        onClick = onOpenInNewPage,
                        index = linkActionIndex++,
                        count = linkActionCount,
                    )
                    // The app that claims the link, right below the browser's
                    // own page: the reader picked this menu on purpose.
                    if (canOpenInApp) {
                        ZenMenuItem(
                            text = { Text(stringResource(R.string.browser_open_in_app)) },
                            onClick = onOpenInApp,
                            index = linkActionIndex++,
                            count = linkActionCount,
                        )
                    }
                    ZenMenuItem(
                        text = { Text(stringResource(R.string.browser_share)) },
                        onClick = onShare,
                        index = linkActionIndex++,
                        count = linkActionCount,
                    )
                }
                if (menu.hasImageActions) {
                    ZenMenuGroupGap()
                    ImageActionRows(
                        menu = menu,
                        saveImage = saveImage,
                        onSaveImage = onSaveImage,
                        onOpenImageInNewPage = onOpenImageInNewPage,
                        onCopyImage = onCopyImage,
                        groupIndex = 1,
                        groupCount = 2,
                    )
                }
            }
        },
        confirmButton = {},
    )
}

/**
 * Long press on an image in a page, with no link around it: its own actions in
 * a dialog. A link peeks in the floating card instead.
 */
@Composable
internal fun ImageMenu(
    menu: BrowserHitMenu,
    onSaveImage: () -> Unit,
    onOpenImageInNewPage: () -> Unit,
    onCopyImage: () -> Unit,
    onDismiss: () -> Unit,
    /** A preview has no browser downloads behind it: it offers no Save. */
    saveImage: Boolean = menu.canSaveImage,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(menu.title, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                ImageActionRows(
                    menu = menu,
                    saveImage = saveImage,
                    onSaveImage = onSaveImage,
                    onOpenImageInNewPage = onOpenImageInNewPage,
                    onCopyImage = onCopyImage,
                    groupIndex = 0,
                    groupCount = 1,
                )
            }
        },
        confirmButton = {},
    )
}

/** The image's rows: save, open and copy, each only where it can act. */
@Composable
private fun ImageActionRows(
    menu: BrowserHitMenu,
    saveImage: Boolean,
    onSaveImage: () -> Unit,
    onOpenImageInNewPage: () -> Unit,
    onCopyImage: () -> Unit,
    /** Where this group sits among the dialog's groups. */
    groupIndex: Int,
    groupCount: Int,
) {
    val imageActions = buildList {
        if (saveImage) add(R.string.browser_image_save to onSaveImage)
        if (menu.canOpenImage) add(R.string.browser_image_open to onOpenImageInNewPage)
        if (menu.canCopyImage) add(R.string.browser_image_copy to onCopyImage)
    }
    ZenMenuGroup(index = groupIndex, count = groupCount) {
        imageActions.forEachIndexed { index, (label, action) ->
            ZenMenuItem(
                text = { Text(stringResource(label)) },
                onClick = action,
                index = index,
                count = imageActions.size,
            )
        }
    }
}

internal fun copyLink(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("URL", url))
    Haptics.perform(context, Haptics.Kind.SELECTION)
}
