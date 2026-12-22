package de.kjell.zencompanion.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.kjell.zencompanion.R
import de.kjell.zencompanion.sync.ZenSpaces
import de.kjell.zencompanion.ui.components.FolderBlock
import de.kjell.zencompanion.ui.components.PinDestinationModel
import de.kjell.zencompanion.ui.components.SplitRow
import de.kjell.zencompanion.ui.components.TabRow
import de.kjell.zencompanion.ui.components.ZenIconView
import de.kjell.zencompanion.ui.theme.LocalZenColors
import de.kjell.zencompanion.ui.theme.ZenType
import de.kjell.zencompanion.ui.theme.rowTitleMaxLines

/** One space page: fixed title row + vertically scrolling tab list (pinned &
 *  normal), with conditional top & bottom strokes when the list is scrollable. */
@Composable
internal fun SpacePageView(
    space: ZenSpaces.ZenSpace,
    onDeleteTab: (String) -> Unit,
    onRenameTab: (String, String) -> Unit,
    onMoveTab: (String, String?) -> Unit = { _, _ -> },
    onPinTab: (String) -> Unit = {},
    onOpenUrl: (String, String?) -> Unit,
) {
    val fallbackName = stringResource(R.string.share_workspace)
    val moveSpaceName = space.name.ifEmpty { fallbackName }
    val moveFolders = PinDestinationModel.folderEntries(space)
    val listState = rememberLazyListState()
    // The open-tabs mirror writes each open page into the space too: the
    // sidebar lists a page once, as the open page it is.
    val openTabs = LocalOpenTabs.current
    val syncedTabs = if (openTabs == null) {
        space.tabs
    } else {
        space.tabs.filterNot { item -> item is ZenSpaces.ZenItem.Tab && openTabs.isOpen(item.tab.url, item.tab.id) }
    }

    val showTopStroke by remember {
        derivedStateOf { listState.canScrollBackward }
    }
    val showBottomStroke by remember {
        derivedStateOf { listState.canScrollForward }
    }

    Column(Modifier.fillMaxSize()) {
        // Space title stays fixed; only the tab list below scrolls.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            // SuperPins: the workspace indicator's name sits in the middle.
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 8.dp),
        ) {
            if (!space.icon.isNullOrEmpty()) {
                // Same 28dp slot + 12dp gap as a tab row's favicon, so the
                // header and the tab titles share one text column.
                Box(Modifier.size(28.dp), contentAlignment = Alignment.CenterStart) {
                    ZenIconView(icon = space.icon, size = 24.dp)
                }
                Spacer(Modifier.width(12.dp))
            }
            Text(
                text = space.name.ifEmpty { fallbackName },
                style = ZenType.spaceTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = rowTitleMaxLines(),
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
        ) {
            for (item in space.pinned) {
                when (item) {
                    is ZenSpaces.ZenItem.Tab -> {
                        item(key = item.id) {
                            // SuperPins: a pinned tab sits on a background of its own,
                            // white at 40% on light spaces and 7% on dark ones.
                            Box(
                                Modifier
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = if (space.theme?.isDarkTheme ?: isSystemInDarkTheme()) 0.07f else 0.4f)),
                            ) {
                                TabRow(
                                    tab = item.tab,
                                    deletable = true,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    currentFolderId = null,
                                    spaceName = moveSpaceName,
                                    moveFolders = moveFolders,
                                    // As in Zen, closing a pin that is open closes the
                                    // page and keeps the pin; only a pin at rest is deleted.
                                    onDelete = {
                                        val open = openTabs?.pageForPin(item.tab.url)
                                        if (open != null) openTabs.onClose(open.id) else onDeleteTab(item.id)
                                    },
                                    onRename = { label -> onRenameTab(item.tab.id, label) },
                                    onMove = { folderId -> onMoveTab(item.tab.id, folderId) },
                                    onOpenUrl = onOpenUrl,
                                )
                            }
                        }
                    }

                    is ZenSpaces.ZenItem.Folder -> {
                        item(key = item.id) {
                            FolderBlock(
                                folder = item.folder,
                                onDeleteTab = onDeleteTab,
                                onRenameTab = onRenameTab,
                                onMoveTab = onMoveTab,
                                spaceName = moveSpaceName,
                                moveFolders = moveFolders,
                                onOpenUrl = onOpenUrl,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    }

                    is ZenSpaces.ZenItem.Split -> {
                        item(key = item.id) {
                            SplitRow(
                                split = item.split,
                                modifier = Modifier.padding(horizontal = 20.dp),
                                onDelete = { onDeleteTab(item.id) },
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }
            }

            // The normal (unpinned) tabs synced via the desktop opt-in
            // `zen.spaces-sync.normal-tabs`, then the pages open on this phone:
            // a new tab joins at the bottom, as in Zen. No separator between
            // pinned and normal tabs (SuperPins: never).
            if (syncedTabs.isNotEmpty()) {
                for (item in syncedTabs) {
                    when (item) {
                        is ZenSpaces.ZenItem.Tab -> {
                            item(key = item.id) {
                                TabRow(
                                    tab = item.tab,
                                    deletable = true,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                    isNormalTab = true,
                                    onDelete = { onDeleteTab(item.id) },
                                    onRename = { label -> onRenameTab(item.tab.id, label) },
                                    onPin = { onPinTab(item.tab.id) },
                                    onOpenUrl = onOpenUrl,
                                )
                            }
                        }

                        is ZenSpaces.ZenItem.Split -> {
                            item(key = item.id) {
                                SplitRow(
                                    split = item.split,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                    onDelete = { onDeleteTab(item.id) },
                                    onOpenUrl = onOpenUrl,
                                )
                            }
                        }

                        is ZenSpaces.ZenItem.Folder -> {
                            item(key = item.id) {
                                FolderBlock(
                                    folder = item.folder,
                                    onDeleteTab = onDeleteTab,
                                    onRenameTab = onRenameTab,
                                    onMoveTab = onMoveTab,
                                    spaceName = moveSpaceName,
                                    moveFolders = moveFolders,
                                    onOpenUrl = onOpenUrl,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (openTabs != null && openTabs.listedIn(space).isNotEmpty()) {
                item(key = "open-tabs") { OpenTabsColumn(space = space) }
            }

            if (space.pinned.isEmpty() && syncedTabs.isEmpty() && openTabs?.listedIn(space).isNullOrEmpty()) {
                item {
                    Text(
                        stringResource(R.string.tabs_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        // The space's own ink, not the theme's grey: the grey
                        // vanished into light space backgrounds.
                        color = LocalZenColors.current.ink60,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(top = 12.dp),
                    )
                }
            }
        }

        // Top Stroke (Visible only when content is scrolled past top edge)
        androidx.compose.animation.AnimatedVisibility(
            visible = showTopStroke,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            HorizontalDivider(
                color = LocalZenColors.current.ink.copy(alpha = 0.22f),
            )
        }

        // Bottom Stroke (Visible only when remaining content extends below bottom edge)
        androidx.compose.animation.AnimatedVisibility(
            visible = showBottomStroke,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            HorizontalDivider(
                color = LocalZenColors.current.ink.copy(alpha = 0.22f),
            )
        }
        }
    }
}
