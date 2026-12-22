package de.kjell.zencompanion.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.kjell.zencompanion.R
import de.kjell.zencompanion.ui.BrowserRepository
import de.kjell.zencompanion.data.OpenPage
import de.kjell.zencompanion.data.PageGroup
import de.kjell.zencompanion.data.SaveKind
import de.kjell.zencompanion.sync.OpenTabMirror
import de.kjell.zencompanion.sync.ZenSpaces
import de.kjell.zencompanion.sync.SpacesSyncService
import de.kjell.zencompanion.ui.browser.BrowserPages
import de.kjell.zencompanion.ui.browser.MiniBrowserViewModel
import de.kjell.zencompanion.ui.components.Favicon
import de.kjell.zencompanion.ui.theme.rowTitleMaxLines
import de.kjell.zencompanion.ui.components.PinDestination
import de.kjell.zencompanion.ui.theme.LocalZenColors
import de.kjell.zencompanion.util.FriendlyError
import de.kjell.zencompanion.util.Haptics
import de.kjell.zencompanion.util.PageTitle
import de.kjell.zencompanion.webapp.shareUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The pages open on this phone, as the sidebar lists them: the tab switcher.
 * They are not a space's: the spaces' own tabs come from the sync, these are
 * the browser's pages, and they sit on top of every space's list.
 */
@Stable
internal class OpenTabs(
    val pages: BrowserPages,
    /** Which Zen tab each open page was written as, by the open-tabs mirror. */
    val mirror: OpenTabMirror,
    val openPages: List<OpenPage>,
    val activeId: String?,
    val spaces: List<ZenSpaces.ZenSpace>,
    val canPin: Boolean,
    val pinsIntoFolders: Boolean,
    val onOpen: (String) -> Unit,
    val onClose: (String) -> Unit,
    val onNewTab: (NewPageKind) -> Unit,
    val onHistory: () -> Unit,
    val onSettings: (() -> Unit)?,
    val onPin: (OpenPage, PinDestination) -> Unit,
    val onSaveGroup: (PageGroup, ZenSpaces.ZenSpace) -> Unit,
    val onBookmark: (OpenPage) -> Unit,
) {
    /** The open pages the list shows: one pinned into a space is that space's row now. */
    val listed: List<OpenPage> = openPages.filterNot { page ->
        page.pinnedUrl != null && PageTitle.sameDocument(page.pinnedUrl, page.url)
    }

    /**
     * The open pages one space lists: those that opened while it was current.
     * A page whose space is gone, or was never known, goes to the first space.
     */
    fun listedIn(space: ZenSpaces.ZenSpace): List<OpenPage> = listed.filter { page ->
        val home = spaces.firstOrNull { it.id == page.spaceId } ?: spaces.firstOrNull()
        home?.id == space.id
    }

    /** The open page a space's pin stands in for, if one is open. */
    fun pageForPin(url: String): OpenPage? = openPages.firstOrNull {
        it.pinnedUrl != null && PageTitle.sameDocument(it.pinnedUrl, url)
    }

    /**
     * Whether a synced tab is one of the open pages already: the sidebar lists
     * it once. The open-tabs mirror's record id says so even while the copy
     * still has the page's earlier address, as the address alone would not.
     */
    fun isOpen(url: String, recordId: String? = null): Boolean {
        // A copy of a page that has just closed stays hidden until it is gone
        // from the snapshot too, instead of showing at the bottom meanwhile.
        if (recordId != null && mirror.isMirrorRecord(recordId)) return true
        return openPages.any { page ->
            page.url == url || (recordId != null && mirror.entry(page.id)?.recordId == recordId)
        }
    }
}

internal val LocalOpenTabs = staticCompositionLocalOf<OpenTabs?> { null }

/**
 * Makes the open pages and what is done with them available to the sidebar,
 * and holds the sheets those actions bring up: the bookmark sheets and the
 * pin error. The sidebar itself stays free of the browser.
 */
@Composable
internal fun OpenTabsHost(
    pages: BrowserPages,
    browserRepository: BrowserRepository,
    signedIn: Boolean,
    spaces: List<ZenSpaces.ZenSpace>,
    drawer: SpacesDrawerState,
    onHistory: () -> Unit,
    onSettings: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openPages by pages.store.pages.collectAsState()
    val activeId by pages.store.activeId.collectAsState()
    var pinErrorRes by remember { mutableStateOf<Int?>(null) }
    var bookmark by remember { mutableStateOf<MiniBrowserViewModel?>(null) }
    val saveKind = if (signedIn &&
        browserRepository.cachedSnapshot?.normalTabsCapability == ZenSpaces.NormalTabsCapability.ENABLED
    ) {
        browserRepository.saveKind()
    } else {
        SaveKind.PINNED
    }

    val tabs = OpenTabs(
        mirror = OpenTabMirror.shared(context),
        pages = pages,
        openPages = openPages,
        activeId = activeId,
        spaces = spaces,
        canPin = signedIn && spaces.isNotEmpty(),
        pinsIntoFolders = saveKind == SaveKind.PINNED,
        onOpen = { id ->
            // Chosen here, it is the current page at once.
            pages.beginSwitching()
            pages.activate(id)
            pages.finishSwitching(afterMs = BrowserPages.CHOSEN_SETTLE_MS)
            drawer.showRequestedPage()
        },
        onClose = { id -> pages.close(id) },
        onNewTab = { kind ->
            pages.releaseSwitchingOrder()
            pages.updateSpaces(spaces, spaces.firstOrNull()?.id.orEmpty())
            pages.openBlank(kind)
            drawer.showRequestedPage()
        },
        onHistory = onHistory,
        onSettings = onSettings,
        onPin = { page, destination ->
            scope.launch {
                try {
                    // Leaving the browser must not cut the write off.
                    withContext(NonCancellable) {
                        browserRepository.addTab(
                            url = page.url,
                            title = PageTitle.headline(page.title, page.url),
                            spaceId = destination.spaceId,
                            folderId = if (saveKind == SaveKind.NORMAL) null else destination.folderId,
                            kind = saveKind,
                        )
                    }
                    // Saved into the space, the page stays open: the sidebar
                    // moves its row from the open pages to the space's pins.
                    pages.store.markPinned(page.id, page.url)
                    Haptics.perform(context, Haptics.Kind.CONFIRM)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    pinErrorRes = FriendlyError.messageRes(e)
                }
            }
        },
        onSaveGroup = { group, space ->
            scope.launch {
                val saved = pages.store.savablePagesIn(group.id)
                if (saved.isEmpty()) return@launch
                try {
                    withContext(NonCancellable) {
                        browserRepository.addFolder(
                            name = group.name,
                            pages = saved.map {
                                SpacesSyncService.FolderPage(
                                    url = it.url,
                                    title = PageTitle.headline(it.title, it.url),
                                )
                            },
                            spaceId = space.id,
                        )
                    }
                    Haptics.perform(context, Haptics.Kind.CONFIRM)
                    saved.forEach { pages.store.markPinned(it.id, it.url) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    pinErrorRes = FriendlyError.messageRes(e)
                }
            }
        },
        onBookmark = { page ->
            // The page's own view model makes the draft, as the page menu's Save tile does.
            pages.session(page.id)?.viewModel?.let { model ->
                model.installBookmarks(liveBookmarkStore(context.applicationContext))
                model.beginBookmark()
                bookmark = model
            }
        },
    )

    CompositionLocalProvider(LocalOpenTabs provides tabs) { content() }

    bookmark?.let { BrowserBookmarkSheetHost(it) }
    pinErrorRes?.let { message ->
        AlertDialog(
            onDismissRequest = { pinErrorRes = null },
            title = { Text(stringResource(R.string.browser_pin_failed)) },
            text = { Text(stringResource(message)) },
            confirmButton = {
                TextButton(onClick = { pinErrorRes = null }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.common_done))
                }
            },
        )
    }
}

/** The sidebar's own buttons: history and settings on the left, the new tab on the right. */
@Composable
internal fun SidebarToolbar(modifier: Modifier = Modifier) {
    val tabs = LocalOpenTabs.current ?: return
    val ink = LocalZenColors.current.ink
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        IconButton(onClick = tabs.onHistory) {
            Icon(Icons.Outlined.History, stringResource(R.string.sidebar_history), tint = ink)
        }
        tabs.onSettings?.let { open ->
            IconButton(onClick = open) {
                Icon(Icons.Outlined.Settings, stringResource(R.string.settings_title), tint = ink)
            }
        }
        Spacer(Modifier.weight(1f))
        // A tap opens a new tab; a long press offers a private or a Little Tara one.
        var newTabMenu by remember { mutableStateOf(false) }
        val context = LocalContext.current
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .combinedClickable(
                        onClick = { tabs.onNewTab(NewPageKind.NORMAL) },
                        onLongClick = {
                            Haptics.perform(context, Haptics.Kind.IMPACT)
                            newTabMenu = true
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.sidebar_new_tab), color = ink)
            }
            NewPageMenu(
                expanded = newTabMenu,
                onDismiss = { newTabMenu = false },
                onNewPrivatePage = { tabs.onNewTab(NewPageKind.PRIVATE) },
                onNewLittleTaraPage = { tabs.onNewTab(NewPageKind.LITTLE_TARA) },
            )
        }
    }
}

/** The open pages, one after the other: the section the sidebar puts above a space's own tabs. */
@Composable
internal fun OpenTabsColumn(modifier: Modifier = Modifier, space: ZenSpaces.ZenSpace? = null) {
    val tabs = LocalOpenTabs.current ?: return
    val listed = if (space == null) tabs.listed else tabs.listedIn(space)
    if (listed.isEmpty()) return
    Column(modifier) {
        for (page in listed) OpenTabRow(tabs, page)
    }
}

/**
 * One open page: its icon and name, the close button at the end. The page on
 * screen is marked, and one that waits unloaded (the browser let go of its
 * WebView) is dimmed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OpenTabRow(tabs: OpenTabs, page: OpenPage, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val zen = LocalZenColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val isActive = page.id == tabs.activeId
    // Better Unloaded Tabs: a tab that is not loaded reads as asleep.
    val unloaded = !isActive && tabs.pages.session(page.id)?.webView == null
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (isActive) zen.ink.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
                .combinedClickable(
                    onClick = { tabs.onOpen(page.id) },
                    onLongClick = { menuOpen = true },
                )
                .padding(start = 8.dp, top = 3.dp, bottom = 3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .then(if (unloaded) Modifier.alpha(UnloadedAlpha).grayscale() else Modifier),
            ) {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    if (page.isPrivate) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = zen.ink, modifier = Modifier.size(20.dp))
                    } else if (page.url.isNotEmpty()) {
                        Favicon(urlString = page.url, size = 24.dp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                page.group?.let { group ->
                    Box(Modifier.size(8.dp).clip(CircleShape).background(groupColor(group)))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = cardTitle(page),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    color = zen.ink,
                    maxLines = rowTitleMaxLines(),
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            IconButton(onClick = { tabs.onClose(page.id) }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.kept_close_page),
                    tint = zen.ink60,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        PageCardMenu(
            expanded = menuOpen,
            page = page,
            store = tabs.pages.store,
            spaces = tabs.spaces,
            canPin = tabs.canPin,
            pinsIntoFolders = tabs.pinsIntoFolders,
            onDismiss = { menuOpen = false },
            onPin = { destination ->
                menuOpen = false
                tabs.onPin(page, destination)
            },
            onSaveGroup = tabs.onSaveGroup,
            onCopy = {
                menuOpen = false
                copyLink(context, page.url)
            },
            onShare = {
                menuOpen = false
                shareUrl(context, page.url, page.title)
            },
            onBookmark = {
                menuOpen = false
                tabs.onBookmark(page)
            },
            onSelect = null,
            onClose = {
                menuOpen = false
                tabs.onClose(page.id)
            },
        )
    }
}

/** The mod greys an unloaded tab out as well as fading it. */
private fun Modifier.grayscale(): Modifier = drawWithContent {
    val paint = Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
        drawContent()
        canvas.restore()
    }
}

/** How faint an unloaded tab is drawn. */
private const val UnloadedAlpha = 0.5f
