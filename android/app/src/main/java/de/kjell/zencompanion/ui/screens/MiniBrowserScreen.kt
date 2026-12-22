package de.kjell.zencompanion.ui.screens

import androidx.compose.material3.FilledTonalIconButton
import de.kjell.zencompanion.data.AddressEntry
import de.kjell.zencompanion.data.AddressKind
import de.kjell.zencompanion.data.hostOf
import de.kjell.zencompanion.data.SearchEssential
import de.kjell.zencompanion.data.SearchEssentialsStore
import de.kjell.zencompanion.ui.browser.PictureInPicture
import de.kjell.zencompanion.ui.browser.PeekOrigin
import de.kjell.zencompanion.ui.browser.PrivateBrowsing
import androidx.compose.foundation.clickable
import de.kjell.zencompanion.ui.browser.fragmentActivity
import de.kjell.zencompanion.ui.browser.PrivateTabLock
import de.kjell.zencompanion.ui.browser.AppLoadClock
import de.kjell.zencompanion.ui.browser.BookmarkStore
import de.kjell.zencompanion.ui.browser.BrowserActionNotice
import de.kjell.zencompanion.ui.theme.BackgroundDark
import de.kjell.zencompanion.ui.theme.PrivatePageDark
import de.kjell.zencompanion.ui.theme.PrivateInk
import de.kjell.zencompanion.ui.theme.ZenLayout
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.os.Build
import androidx.fragment.app.FragmentActivity
import android.view.WindowManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import android.os.Handler
import android.os.Looper
import android.view.inputmethod.InputMethodManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewFeature
import de.kjell.zencompanion.R
import de.kjell.zencompanion.util.FriendlyError
import de.kjell.zencompanion.sync.BookmarksReadOnlyException
import de.kjell.zencompanion.sync.BookmarksSyncService
import de.kjell.zencompanion.sync.BookmarkNode
import de.kjell.zencompanion.sync.ZenSpaces
import de.kjell.zencompanion.sync.SpacesSyncService
import de.kjell.zencompanion.ui.BrowserRepository
import de.kjell.zencompanion.ui.browser.BrowserDownload
import de.kjell.zencompanion.ui.browser.AddressEditClose
import de.kjell.zencompanion.ui.browser.AddressEditExit
import de.kjell.zencompanion.ui.browser.submitOnEnter
import de.kjell.zencompanion.ui.browser.BrowserDownloadCentre
import de.kjell.zencompanion.ui.browser.BarGlow
import de.kjell.zencompanion.ui.browser.BarGlowSampler
import de.kjell.zencompanion.ui.browser.BrowserPages
import de.kjell.zencompanion.ui.browser.LocalBarGlow
import de.kjell.zencompanion.ui.browser.barGround
import android.view.ViewTreeObserver
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import de.kjell.zencompanion.ui.browser.DownloadFailure
import de.kjell.zencompanion.ui.browser.DownloadState
import de.kjell.zencompanion.ui.browser.DownloadSummary
import de.kjell.zencompanion.ui.browser.DownloadTask
import de.kjell.zencompanion.ui.browser.MiniBrowserViewModel
import de.kjell.zencompanion.ui.browser.PageSession
import de.kjell.zencompanion.ui.browser.downloadPercent
import de.kjell.zencompanion.ui.browser.downloadReferrer
import de.kjell.zencompanion.ui.browser.downloadSummary
import de.kjell.zencompanion.data.BrowserSettings
import de.kjell.zencompanion.ui.browser.translation.PageTranslationMessage
import de.kjell.zencompanion.ui.browser.translation.PageTranslationState
import de.kjell.zencompanion.ui.browser.translation.PageTranslationTrigger
import de.kjell.zencompanion.ui.browser.translation.SiteRuleAction
import de.kjell.zencompanion.ui.browser.translation.parsePageTranslationMessage
import de.kjell.zencompanion.ui.browser.translation.showTranslationFailure
import de.kjell.zencompanion.ui.browser.translation.siteRuleAction
import de.kjell.zencompanion.ui.browser.translation.translationLanguageName
import de.kjell.zencompanion.data.BlockCategory
import de.kjell.zencompanion.data.BookmarkDestination
import de.kjell.zencompanion.data.BookmarksSaving
import de.kjell.zencompanion.data.BookmarksSource
import de.kjell.zencompanion.data.ContentBlocking
import de.kjell.zencompanion.data.ContentBlockingSettings
import de.kjell.zencompanion.data.ForceDarkSchedule
import de.kjell.zencompanion.data.OpenPage
import de.kjell.zencompanion.data.SaveKind
import de.kjell.zencompanion.data.TranslationSettings
import de.kjell.zencompanion.data.siteTranslationKey
import de.kjell.zencompanion.ui.components.BookmarkDraft
import de.kjell.zencompanion.ui.components.PinDestination
import de.kjell.zencompanion.ui.components.PinDestinationPicker
import de.kjell.zencompanion.ui.components.SaveKindMenuButton
import de.kjell.zencompanion.ui.components.nonBrowserApp
import de.kjell.zencompanion.ui.components.openURLExternally
import de.kjell.zencompanion.ui.components.openURLInApp
import de.kjell.zencompanion.ui.motion.DragValue
import de.kjell.zencompanion.ui.motion.rememberReducedMotion
import de.kjell.zencompanion.ui.sendtab.SendToDeviceMenu
import de.kjell.zencompanion.ui.share.LongScreenshot
import de.kjell.zencompanion.ui.share.PageShareAction
import de.kjell.zencompanion.ui.share.PageShareActions
import de.kjell.zencompanion.ui.components.BookmarkSaveSheet
import de.kjell.zencompanion.ui.sheets.QrCodeSheet
import de.kjell.zencompanion.ui.theme.LocalZenColors
import de.kjell.zencompanion.ui.theme.ZenMenu
import de.kjell.zencompanion.ui.theme.ZenMenuGroup
import de.kjell.zencompanion.ui.theme.ZenMenuItem
import de.kjell.zencompanion.ui.theme.ZenTheme
import de.kjell.zencompanion.ui.theme.Nebelwald
import de.kjell.zencompanion.ui.theme.nebelwaldBackground
import de.kjell.zencompanion.ui.theme.liftBorder
import de.kjell.zencompanion.ui.theme.zenMenuItemColors
import de.kjell.zencompanion.util.Haptics
import de.kjell.zencompanion.webapp.sharePage
import de.kjell.zencompanion.webapp.shareUrl
import de.kjell.zencompanion.util.PageTitle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Mutable scroll bookkeeping: read on every packet, never rendered directly. */
private class ScrollTracker {
    var lastY = 0
    var downRun = 0
}

/** How far the tapped card has grown when it covers the screen to the eye. */
private const val CardFilledScreen = 0.985f

/** Space between two pages while they slide past each other. */
private val PageGap = 12.dp

/**
 * Whether the first frame shows a page rather than the deck, which decides
 * whether the page's chrome is drawn and where the deck stands.
 *
 * The deck's own saved state is what decides it, not how the browser was
 * opened: a recreated activity (a system theme flip, a font-size change) asks
 * for its launch destination's "overview first" again while the restored
 * state may already sit on a page. Starting from the launch request alone
 * left the page's chrome invisible until the deck was left and re-entered.
 */
internal fun showsPageOnFirstFrame(overviewShowing: Boolean): Boolean = !overviewShowing

/**
 * The drawer asked for a page the browser has not shown yet. [seen] is the
 * count the screen read while it composed, so a request that arrived before
 * the collector started still counts: the link a launch carries opens from an
 * effect that runs first, and its overview has to go for the page all the
 * same.
 */
internal fun pageRequestedSince(requests: Int, seen: Int): Boolean = requests > seen

/**
 * The browser: the page on screen with its chrome. The open pages are
 * switched from the sidebar, the spaces drawer behind this card.
 * The pages themselves live in [pages]; closing this screen does not end them.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun MiniBrowserScreen(
    pages: BrowserPages,
    /** Signed out the browser is the same, without the pin path. */
    signedIn: Boolean,
    /** A cold start onto the page that was on screen last. */
    startsOnLastPage: Boolean = false,
    /** A cold start onto a new page with its address field up. */
    startsWithNewPage: Boolean = false,
    /** Set when the app came back without its pages, after the process died. */
    launchUrl: String?,
    launchTitle: String?,
    currentSpace: ZenSpaces.ZenSpace,
    allSpaces: List<ZenSpaces.ZenSpace>,
    browserRepository: BrowserRepository,
    /** Darken every page through Dark Reader, when [forceDarkSchedule] says. */
    forceDark: Boolean,
    /** Always, or only while the device is dark. */
    forceDarkSchedule: ForceDarkSchedule,
    /** Minimal controls: the page keeps only the dock, with the rest in the menu. */
    minimalChrome: Boolean = false,
    /** A long press on a link previews it; off falls back to the plain menu. */
    linkPreviews: Boolean = true,
    /** The essentials row of the search layer, resolved from its source. */
    essentials: List<SearchEssential> = emptyList(),
    /** The browser goes with nothing left on screen. */
    onDismiss: () -> Unit,
    /** The history, over the browser; the sidebar's button opens the same one. */
    onOpenUrl: (String) -> Unit = {},
    onSelectSpace: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // The spaces behind the browser, when this screen is the app's screen:
    // then the browser never leaves, it only gets out of the spaces' way.
    val drawer = LocalSpacesDrawer.current
    /** The downloads list, kept the same way as the history beside it. */
    var downloadsVisible by rememberSaveable { mutableStateOf(false) }
    // Still set after the process died: the page to come back to is then the
    // last one in use, not the one this browser was first opened with.
    var launched by rememberSaveable { mutableStateOf(false) }
    // Runs once, inside the first composition: everything below reads the page it opens.
    @Suppress("RememberReturnType")
    remember {
        pages.updateSpaces(allSpaces, currentSpace.id)
        if (pages.active == null) {
            // A cold start onto the last page: it is simply there, with no way
            // in of its own. Otherwise the page a choice in the spaces brought.
            val lastUsed = if (launched || startsOnLastPage) {
                pages.store.pages.value.maxByOrNull { it.lastUsedAt }
            } else {
                null
            }
            if (lastUsed != null) {
                pages.activate(lastUsed.id)
            } else if (startsWithNewPage || launchUrl != null) {
                pages.open(launchUrl, launchTitle)
            }
        }
        launched = true
    }
    // Every page's pin path reads the spaces from its view model. A sign-in,
    // a sync or an entry into demo after this screen first composed must reach
    // the pages as well: the remember above ran once, when there were no
    // spaces yet, and a page opened afterwards inherits that empty list — its
    // "Save to Zen…" would open nothing.
    LaunchedEffect(allSpaces, currentSpace.id) {
        pages.updateSpaces(allSpaces, currentSpace.id)
    }
    val session = pages.active
    // The reader covers this page: while it is open the download question
    // cannot be shown, so automatic preparation waits.
    val readerOpen = session?.let { active ->
        val activeState by active.viewModel.state.collectAsState()
        activeState.readerArticle != null
    } ?: false
    // A page that just came on screen can ask for the language pack it needs:
    // the download question is only shown on the page the reader looks at.
    // The site rule may have changed while this tab waited in the background,
    // so the current document is checked again before the run resumes. The
    // reader covers the page without changing the active tab, so closing it
    // counts as the page coming on screen.
    LaunchedEffect(session?.id, readerOpen) {
        if (readerOpen) return@LaunchedEffect
        val tab = session ?: return@LaunchedEffect
        // The rules and the tab's memory are read again now, not replayed from
        // when the run was first asked for: the reader may have changed a rule
        // while the page waited. Null blocks the run.
        // An automatic download question still waiting on this page reads the
        // rule too: another page may have marked the site "Never" meanwhile.
        tab.translation.revalidateDownloadPrompt()
        tab.translation.pageBecameActive(
            autoTranslationTrigger(context, tab, tab.viewModel.state.value.currentUrl),
        )
    }
    PrivateLockEvents(
        pages = pages,
        session = session,
        showOverview = false,
        pageFloats = false,
    )

    /**
     * The way out of a page. With the spaces behind the browser it closes,
     * and the sidebar comes in once no page is left.
     */
    fun leaveBrowser() {
        if (drawer == null) {
            pages.leaveBrowser()
            onDismiss()
            return
        }
        pages.active?.let { pages.close(it.id) }
        // Nothing left to show: the sidebar comes in, not another blank page.
        if (pages.store.pages.value.isEmpty()) drawer.open()
    }

    // With no page the card has nothing to show: the sidebar stays open, and
    // a sidebar closed over nothing starts a page of its own instead.
    LaunchedEffect(session == null, drawer?.isOpen) {
        if (session != null) return@LaunchedEffect
        when {
            drawer == null -> onDismiss()
            drawer.isOpen -> Unit
            else -> pages.open(null)
        }
    }

    /** An address opened over the browser, from the history or the download list. */
    fun openPageAddress(url: String) {
        // A page whose renderer died has no WebView to load into.
        val active = pages.active
        val view = active?.webView
        if (active != null && view != null) {
            AppLoadClock.mark(view)
            view.loadUrl(url)
        } else {
            pages.open(url)
        }
    }

    Box(modifier.fillMaxSize()) {
        if (session != null) {
            BrowserPageScreen(
                session = session,
                pages = pages,
                signedIn = signedIn,
                currentSpace = currentSpace,
                allSpaces = allSpaces,
                browserRepository = browserRepository,
                forceDark = forceDark,
                forceDarkSchedule = forceDarkSchedule,
                minimalChrome = minimalChrome,
                linkPreviews = linkPreviews,
                essentials = essentials,
                onOpenDownloads = { downloadsVisible = true },
                onSelectSpace = onSelectSpace,
                onLeave = ::leaveBrowser,
            )
        }
    }

    if (downloadsVisible) {
        BrowserDownloadsScreen(
            onOpenPage = { url ->
                downloadsVisible = false
                openPageAddress(url)
            },
            onClose = { downloadsVisible = false },
        )
    }
}

/** A new page nothing has loaded in yet. */
/**
 * The bookmark store a page reads and writes: both sources, as the app has
 * them on. The page's Save tile and a link preview's Save use the same one.
 */
internal fun liveBookmarkStore(appContext: Context): BookmarkStore = object : BookmarkStore {
        override fun effectiveSources() = BookmarksSaving.effectiveSources(appContext)
        override fun isBookmarked(url: String) = BookmarksSaving.isBookmarked(appContext, url)
        override fun defaultDestination() = BookmarksSaving.defaultDestination(appContext)
        override fun destination(url: String, source: BookmarksSource) =
            BookmarksSaving.destination(appContext, url, source)
        override fun storedTitle(url: String, source: BookmarksSource) =
            BookmarksSaving.savedTitle(appContext, url, source)
        override fun trees() = BookmarksSaving.effectiveSources(appContext)
            .associateWith { BookmarksSaving.tree(appContext, it).orEmpty() }
        override suspend fun treesFetched(): Map<BookmarksSource, List<BookmarkNode>> =
            withContext(Dispatchers.IO) {
                val cached = BookmarksSaving.effectiveSources(appContext)
                    .associateWith { BookmarksSaving.tree(appContext, it) }
                    .mapValues { it.value.orEmpty() }
                // No cached Zen tree yet (Save before the bookmarks page was
                // ever opened): read the folders now, so the sheet offers the
                // account's places. A failed read keeps the root fallback.
                if (cached[BookmarksSource.ZEN]?.isEmpty() == true) {
                    runCatching { BookmarksSyncService.fetchTree(appContext) }.getOrNull()
                        ?.let { cached + (BookmarksSource.ZEN to it) }
                        ?: cached
                } else {
                    cached
                }
            }
        override suspend fun save(url: String, title: String, destination: BookmarkDestination) =
            BookmarksSaving.save(appContext, url, title, destination)
        override suspend fun move(
            url: String,
            title: String,
            from: BookmarkDestination,
            to: BookmarkDestination,
        ) = BookmarksSaving.move(appContext, url, title, from, to)
        override suspend fun confirmPlacement(
            url: String,
            title: String,
            destination: BookmarkDestination,
        ) = BookmarksSaving.confirmPlacement(appContext, url, destination)
        override suspend fun refresh() = BookmarksSaving.refresh(appContext)
        override fun errorText(error: Exception) =
            if (error is BookmarksReadOnlyException) {
                appContext.getString(R.string.bookmark_zen_read_only)
            } else {
                appContext.getString(FriendlyError.messageRes(error))
            }
    }

/**
 * One bookmark sheet for several pages: where they go, then one check saves
 * them all. A page already bookmarked stays where it is.
 */
@Composable
internal fun TabsBookmarkSheet(models: List<MiniBrowserViewModel>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var drafts by remember(models) { mutableStateOf<List<Pair<MiniBrowserViewModel, BookmarkDraft>>?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(models) {
        val store = liveBookmarkStore(context.applicationContext)
        drafts = models.mapNotNull { model ->
            model.installBookmarks(store)
            model.makeBookmarkDraft()?.takeIf { it.existing == null }?.let { model to it }
        }
    }
    val ready = drafts ?: return
    val first = ready.firstOrNull()?.second
    if (first == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    BookmarkSaveSheet(
        // The card names the tabs, not the first one.
        draft = first.copy(title = stringResource(R.string.bookmark_tabs_title, ready.size), url = ""),
        isSaving = saving,
        error = error,
        titleEditable = false,
        onDismiss = { if (!saving) onDismiss() },
        onSave = { _, destination ->
            saving = true
            error = null
            scope.launch {
                var failure: String? = null
                for ((model, draft) in ready) {
                    failure = model.commitBookmark(draft.copy(destination = destination))
                    if (failure != null) break
                }
                saving = false
                if (failure == null) onDismiss() else error = failure
            }
        },
    )
}

/** The bookmark sheet for a page's open draft: save or move, then close. */
@Composable
internal fun BrowserBookmarkSheetHost(viewModel: MiniBrowserViewModel, locked: Boolean = false) {
    val bookmarkDraft by viewModel.bookmarkDraft.collectAsState()
    var bookmarkSaving by remember { mutableStateOf(false) }
    var bookmarkError by remember { mutableStateOf<String?>(null) }
    val bookmarkScope = rememberCoroutineScope()
    // A private page that locks takes its sheet along, and a draft that is
    // ready only after the lock is dropped: its title stays under the cover.
    LaunchedEffect(locked, bookmarkDraft) {
        if (locked && bookmarkDraft != null) {
            bookmarkError = null
            viewModel.dismissBookmarkSheet()
        }
    }
    bookmarkDraft?.takeUnless { locked }?.let { open ->
        BookmarkSaveSheet(
            draft = open,
            isSaving = bookmarkSaving,
            error = bookmarkError,
            onDismiss = {
                if (!bookmarkSaving) {
                    bookmarkError = null
                    viewModel.dismissBookmarkSheet()
                }
            },
            onSave = { title, destination ->
                bookmarkSaving = true
                bookmarkError = null
                bookmarkScope.launch {
                    val failure = viewModel.commitBookmark(
                        open.copy(title = title, destination = destination),
                    )
                    bookmarkSaving = false
                    if (failure == null) {
                        viewModel.dismissBookmarkSheet()
                    } else {
                        bookmarkError = failure
                    }
                }
            },
        )
    }
}

private fun PageSession.isBlank(state: MiniBrowserViewModel.State): Boolean =
    startUrl.isEmpty() && state.currentUrl.isEmpty() && state.pageError == null

/** What a new private page shows until something loads in it. */
@Composable
private fun PrivatePageNote() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 160.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_incognito),
            contentDescription = null,
            tint = PrivateInk,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.browser_incognito_note),
            style = MaterialTheme.typography.titleLarge,
            color = PrivateInk,
        )
    }
}

/** The floating page's outline: rounded, and short of the strip under the page. */
/** The bottom [height] pixels of a box: a page's bar strip alone. */
private class BottomStrip(private val height: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, (size.height - height).coerceAtLeast(0f), size.width, size.height))
}

private class PageCardClip(
    private val radius: Float,
    private val topRadius: Float,
    private val topCut: Float,
    private val bottomCut: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(
            RoundRect(
                left = 0f,
                top = topCut,
                right = size.width,
                bottom = size.height - bottomCut,
                topLeftCornerRadius = CornerRadius(topRadius),
                topRightCornerRadius = CornerRadius(topRadius),
                bottomRightCornerRadius = CornerRadius(radius),
                bottomLeftCornerRadius = CornerRadius(radius),
            ),
        )
}

/** The live page between full screen and its card, scaled about the bottom edge. */
private class PageCardPose(
    val x: Float,
    val y: Float,
    val scale: Float,
    val corner: Float,
    /** What is cut off the page's bottom: the bar's strip, or all a grid cell does not show. */
    val cut: Float,
)

private const val PullCommitPoint = 0.16f

@SuppressLint("SetJavaScriptEnabled")
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun BrowserPageScreen(
    session: PageSession,
    pages: BrowserPages,
    /** Signed out the bar has no pin control. */
    signedIn: Boolean,
    currentSpace: ZenSpaces.ZenSpace,
    allSpaces: List<ZenSpaces.ZenSpace>,
    browserRepository: BrowserRepository,
    forceDark: Boolean,
    forceDarkSchedule: ForceDarkSchedule,
    /** Minimal controls: the page keeps only the dock, with the rest in the menu. */
    minimalChrome: Boolean,
    /** A long press on a link previews it; off falls back to the plain menu. */
    linkPreviews: Boolean,
    /** The essentials row of the search layer, resolved from its source. */
    essentials: List<SearchEssential>,
    /** The downloads sheet, shown over the browser, not over a page. */
    onOpenDownloads: () -> Unit,
    onSelectSpace: (Int) -> Unit,
    /** The page closes; with no page left the sidebar comes in. */
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageVisible = true
    val showsLockCover = true
    val colorArrives = false
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // The view whose window owns the IME.
    val hostView = LocalView.current
    // Hide through the window's inset controller while the address field still
    // holds the IME: the request must not wait for the composer to leave.
    fun hideAddressKeyboard() {
        context.activity()?.window?.let { window ->
            WindowCompat.getInsetsController(window, hostView)
                .hide(WindowInsetsCompat.Type.ime())
        }
    }
    // The spaces own Back while they are open: they close first.
    val spacesDrawer = LocalSpacesDrawer.current
    val drawerOpen = spacesDrawer?.isOpen == true

    val viewModel = session.viewModel
    val webView = session.webView
    val blocker = session.blocker
    val scope = rememberCoroutineScope()
    // Locked: the card's cover stays on the page and only the dock is over it.
    val lock by PrivateTabLock.state.collectAsState()
    val locked = lock.isLocked(session.privateLockId)
    val unlockPage: () -> Unit = {
        context.fragmentActivity()?.let { activity ->
            scope.launch { unlockFront(activity, pages, session) }
        }
    }
    // Written by the finger in the event that moved it, so the page follows
    // the bar with no coroutine in between. The spring on release takes it
    // over from wherever the finger let go.
    val pageSwipe = remember { DragValue(0f) }
    // A swipe or a pull has the finger. The address pill must not take the
    // release for a tap on itself: iOS guards its address button with the same
    // `swiping`/`pulling` flags.
    var barGesture by remember { mutableStateOf(false) }
    fun barGestureEnded() {
        // A beat later: the release still belongs to the gesture, not a tap.
        scope.launch {
            withFrameNanos { }
            withFrameNanos { }
            barGesture = false
        }
    }
    // At the end of a swipe the plate already shows the new page's color.
    var colorJumps by remember { mutableStateOf(false) }
    val shownSession by rememberUpdatedState(session)
    var paneWidth by remember { mutableIntStateOf(0) }
    val pageGapPx = with(LocalDensity.current) { PageGap.toPx() }
    /** The link or image a long press is asking about. */
    var hitMenu by remember { mutableStateOf<BrowserHitMenu?>(null) }
    /** The page being sent to another device, address and title. */
    var qrTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    // One set for the screen: a page's file bridge and its download must match.
    val requests = rememberBrowserPageRequests(pages)
    // Keyed: a collector carried over to another page reads the old page's
    // state for its first frames, and the bar would show that page's colors.
    val state by key(session.id) { viewModel.state.collectAsState() }
    // This page's translation, as the menu and the download question show it.
    val translation by key(session.id) { session.translation.state.collectAsState() }
    // Without the message listener no page script can report back, so the row
    // would only ever sit at "Translating…".
    val translationSupported = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
    }
    // The browser's downloads, not this page's: a popup that started a file
    // may be gone while the capsule still reports it here.
    val downloadTasks by BrowserDownloadCentre.tasks.collectAsState()

    // The Save tile's bookmarks: this screen holds the Context, the view model
    // holds the state. Any write in this process refreshes the tile.
    LaunchedEffect(viewModel) {
        val appContext = context.applicationContext
        viewModel.installBookmarks(liveBookmarkStore(appContext))
        BookmarksSaving.changes.collect { viewModel.refreshBookmarkState() }
    }

    // The address field looks through the pages open on this phone. A private
    // page belongs to its own profile and stays out of a normal page's list.
    DisposableEffect(viewModel) {
        viewModel.openTabEntries = {
            pages.store.pages.value
                .filter { !it.isPrivate && it.url.isNotEmpty() }
                .map { AddressEntry(AddressKind.OPEN_TAB, it.title.ifEmpty { hostOf(it.url) }, it.url) }
        }
        // The view model outlives the screen; it must not keep the screen's pages.
        onDispose { viewModel.openTabEntries = { emptyList() } }
    }

    // Scroll-driven bar: tucks away on the way down, returns on the way up.
    var barHidden by remember { mutableStateOf(false) }
    // Written on every scroll packet; a state write would recompose the screen.
    val scroll = remember { ScrollTracker() }

    // The bar's faint colour cast, read off the screen from the page's last
    // visible rows (see `BarGlow`). Every draw of the window pokes the
    // sampler; it reads at most every 80 ms and only while the bar shows.
    val barGlow = remember { BarGlow() }
    val glowSampler = remember { BarGlowSampler(barGlow) }
    LaunchedEffect(barGlow) { barGlow.run { withFrameNanos { it } } }
    DisposableEffect(hostView) {
        glowSampler.window = context.activity()?.window
        val listener = ViewTreeObserver.OnDrawListener { glowSampler.poke() }
        val observer = hostView.viewTreeObserver
        observer.addOnDrawListener(listener)
        onDispose {
            if (observer.isAlive) observer.removeOnDrawListener(listener)
            glowSampler.dispose()
        }
    }

    val onPageScroll: (Int, Boolean) -> Unit = { scrollY, userDriven ->
        val step = barScrollStep(
            delta = scrollY - scroll.lastY,
            scrollY = scrollY,
            downRun = scroll.downRun,
            userDriven = userDriven,
        )
        scroll.lastY = scrollY
        scroll.downRun = step.downRun
        when (step.decision) {
            BarScrollDecision.KEEP -> Unit
            BarScrollDecision.SHOW -> barHidden = false
            BarScrollDecision.HIDE -> barHidden = true
        }
    }

    // Another page came on screen: the chrome starts over for it.
    LaunchedEffect(session.id) {
        barHidden = false
        scroll.downRun = 0
        scroll.lastY = 0
    }

    val blockingSettings by ContentBlocking.settings.collectAsState()
    val consentBundle = remember { ContentBlocking.consentScript(context) }
    val focusRequester = remember { FocusRequester() }

    // A new document, a failed load or a notice all mean the chrome must come
    // back: the scroll-driven hide only ever belongs to a page that scrolls.
    LaunchedEffect(state.notice) {
        if (state.notice != null) {
            barHidden = false
            scroll.downRun = 0
        }
    }

    DisposableEffect(session.id) {
        onDispose { viewModel.commitPendingPinSave() }
    }

    // A page that slid in blank is in its search from its first frame: the
    // bar it would have for a moment before is never seen.
    fun arrivesInSearch(arriving: PageSession) {
        if (!arriving.opensWithSearch) return
        arriving.opensWithSearch = false
        arriving.viewModel.beginAddressEdit()
    }

    // A new page goes straight into the address field.
    LaunchedEffect(session.id) {
        // Not a locked private one: it has no address bar until it is open.
        if (session.opensWithSearch && !locked) {
            session.opensWithSearch = false
            viewModel.beginAddressEdit()
        }
    }

    // The page in front just locked: nothing of it may stay above its cover.
    // The menu folds, an address edit ends and a link's preview goes.
    LaunchedEffect(locked) {
        if (!locked) return@LaunchedEffect
        viewModel.collapseMenu()
        if (viewModel.state.value.isAddressFocused) {
            viewModel.endAddressEdit()
            focusManager.clearFocus()
        }
        if (viewModel.state.value.findVisible) viewModel.closeFind()
        hitMenu = null
        pages.endPeek()
        // The page under the cover lets go of the keyboard it may have had.
        session.webView?.clearFocus()
        focusManager.clearFocus(force = true)
        // A video in full screen sits above the whole browser: it goes.
        requests.exitFullscreen()
        // The dock stays over the cover, however far the page was scrolled.
        barHidden = false
    }

    // A translation that could not happen says why once, then the menu goes
    // back to its plain label so the next tap can try again.
    LaunchedEffect(translation) {
        val failed = translation as? PageTranslationState.Failed ?: return@LaunchedEffect
        showTranslationFailure(context, failed.reason)
        session.translation.clearFailure()
    }

    // The composer is only composed while the address is being edited, so the
    // focus request has to wait for it: a request made before the field exists
    // is an unattached FocusRequester and leaves the bar dead under the finger.
    LaunchedEffect(state.isAddressFocused, session.holdsSearch) {
        if (state.isAddressFocused && !session.holdsSearch) {
            focusRequester.requestFocus()
        }
    }

    /** The field sent this page somewhere: it is no blank new page any more. */
    var addressSubmitted by remember(session.id) { mutableStateOf(false) }

    /**
     * A new page nothing was typed into ends when its edit ends: a blank tab is
     * never left behind. The page before it comes back, or the tab switcher
     * when there is none; a page that loaded stays as it is.
     */
    fun closeIfStillEmpty() {
        val previous = pages.store.neighbours().first
        when (
            AddressEditExit.of(
                submitted = addressSubmitted,
                loaded = state.currentUrl.isNotEmpty() || session.startUrl.isNotEmpty(),
                previousExists = previous != null,
            )
        ) {
            AddressEditExit.KEEP_PAGE -> Unit
            AddressEditExit.SHOW_TAB_SWITCHER -> {
                pages.discard(session.id)
                // The sidebar comes in over what is left, not another blank page.
                spacesDrawer?.open()
            }
            AddressEditExit.REACTIVATE_PREVIOUS -> scope.launch {
                // The way back runs the way it came: the page before slides in, live.
                pages.prepareNeighbours()
                pageSwipe.animateTo(paneWidth + pageGapPx, tween(300, easing = FastOutSlowInEasing))
                colorJumps = true
                // The page that slid in stays; closing alone would pick by list.
                previous?.let { pages.activate(it.id) }
                pages.discard(session.id)
                pageSwipe.snap(0f)
                withFrameNanos { }
                withFrameNanos { }
                colorJumps = false
            }
        }
    }

    // Back handling. The spaces close first; while they are open the system
    // back belongs to them, not to the page.
    BackHandler(enabled = !drawerOpen) {
        when {
            state.findVisible -> viewModel.closeFind()
            // The menu sits over everything, the reader too: it closes first.
            // Site Settings is a page inside the menu: back returns to the
            // menu's own page, not out of the browser.
            state.menuSiteSettings -> viewModel.closeSiteSettings()
            state.menuExpanded -> viewModel.collapseMenu()
            state.readerArticle != null -> viewModel.closeReader()
            else -> when (viewModel.onBackPressed(webView?.canGoBack() == true)) {
                MiniBrowserViewModel.BackAction.Handled -> Unit
                // The edit ended: a new page nothing was typed into ends with
                // it (see the effect below).
                MiniBrowserViewModel.BackAction.ClearAddressFocus -> focusManager.clearFocus()
                MiniBrowserViewModel.BackAction.GoBack -> goBackPastError(webView, state, viewModel)
                MiniBrowserViewModel.BackAction.Dismiss ->
                    // A page a link opened ends, and its opener comes back.
                    if (pages.canReturnToOpener(session.id)) pages.close(session.id) else onLeave()
            }
        }
    }

    val essentialsState by SearchEssentialsStore.state.collectAsState()
    val effectiveUrl = state.failedUrl.takeIf { state.pageError != null && it.isNotEmpty() }
        ?: webView?.url
        ?: state.currentUrl.ifEmpty { session.startUrl }

    // The share sheet's extra actions need a page that is on screen.
    val pageShareActions = buildList {
        if (webView != null && state.pageError == null && SendToDeviceMenu.isWebAddress(effectiveUrl)) {
            add(PageShareAction.PRINT)
            add(PageShareAction.QR_CODE)
            add(PageShareAction.LONG_SCREENSHOT)
        }
    }
    // The page's address and title are taken when the sheet opens, so a later
    // navigation cannot change what a tap on it acts on.
    val openShareSheet = {
        val url = effectiveUrl
        val title = state.currentTitle
        // The pull-up menu closes with the share sheet's opening, or the
        // screenshot would show it over the page.
        viewModel.collapseMenu()
        PageShareActions.listen { action ->
            when (action) {
                PageShareAction.PRINT -> webView?.let { printPage(context, it, title, url) }
                PageShareAction.QR_CODE -> qrTarget = url to title
                PageShareAction.LONG_SCREENSHOT -> scope.launch {
                    // The menu and the share sheet take a moment to leave the
                    // window; the copy must not catch them.
                    delay(OverlayLeaveMillis)
                    val host = context.activity()
                    val shot = if (host != null && webView != null) {
                        LongScreenshot.capture(host, webView)
                    } else {
                        null
                    }
                    if (shot != null) LongScreenshot.share(context, shot, title)
                }
            }
        }
        // A shortcut would outlive the private page, and a failed load has no
        // page to add.
        val addable = webView.takeUnless { session.isPrivate || state.pageError != null }
        sharePage(context, addable, url, title, pageShareActions)
    }

    // "Translate page" needs a web document to read: an empty new tab has
    // nothing to translate, and neither has a failed load, whose error panel
    // stands where no page is. The row stays while a translation is under way
    // or done, so "Show original" is always there to put the page back.
    val canTranslatePage = translationSupported && (
        translation.isBusy ||
            translation is PageTranslationState.Translated ||
            (state.pageError == null && effectiveUrl.isNotEmpty() && effectiveUrl != "about:blank")
        )

    /** One path for typed text, a tapped suggestion and a suggestion search. */
    fun openAddressTarget(target: String) {
        if (target.isEmpty()) return
        if (loadsInWebView(target)) {
            webView?.let { view ->
                // A Hard Reload's no-cache mode is for that one load only: a
                // typed address must not inherit it.
                if (!view.settings.blockNetworkLoads) {
                    view.settings.cacheMode = WebSettings.LOAD_DEFAULT
                }
                AppLoadClock.mark(view)
                view.loadUrl(target)
            }
        } else if (!openURLExternally(context, Uri.parse(target))) {
            // An address that names another app's scheme never reaches the
            // WebView.
            viewModel.onLinkUnavailable()
        }
    }


    fun finishAddressEdit() {
        focusManager.clearFocus()
        keyboardController?.hide()
        viewModel.endAddressEdit()
    }

    // The edit ended, however it ended: a tap on the page, Cancel, Back or the
    // keyboard going away. A new page nothing was typed into ends with it.
    // Only an edit that started here ends one; the first frame is not an edit.
    var editedAddress by remember { mutableStateOf(false) }
    LaunchedEffect(state.isAddressFocused) {
        if (state.isAddressFocused) {
            editedAddress = true
        } else if (editedAddress) {
            editedAddress = false
            closeIfStillEmpty()
        }
    }

    // The keys go down before the field lets go, as on Back: the edit ends with
    // them, so an empty new page does not stay behind a dismissed keyboard.
    // Only a keyboard that was up counts, or the field would end the moment it
    // opens, before the keys have risen.
    val imeVisible = WindowInsets.isImeVisible
    var imeWasUp by remember { mutableStateOf(false) }
    LaunchedEffect(state.isAddressFocused, imeVisible) {
        if (!state.isAddressFocused) {
            imeWasUp = false
            return@LaunchedEffect
        }
        if (imeVisible) {
            imeWasUp = true
        } else if (imeWasUp) {
            imeWasUp = false
            finishAddressEdit()
        }
    }

    /**
     * Reload the page, remembering where the reader was: the reloaded document
     * may otherwise land somewhere else. The bar's button and a page pull share
     * this path, and a fresh load takes the error panel away with it.
     *
     * [bypassCache] is the long press' Hard Reload: this one load skips the
     * cache, so the document and its files come from the network. The page's
     * WebView goes back to its normal cache once the load finishes. Cookies and
     * the page's storage are untouched.
     */
    fun reloadPage(bypassCache: Boolean = false) {
        webView?.let { view ->
            session.reloadScroll = view.scrollY
            if (bypassCache) view.settings.cacheMode = WebSettings.LOAD_NO_CACHE
            view.reload()
        }
    }

    // A private page is dark, whatever the system says.
    val defaultSurface = if (session.isPrivate) PrivatePageDark else MaterialTheme.colorScheme.surface
    // The error panel sits on the surface color. The failed load leaves the
    // previous page's color behind, so the bar ignores it while it shows.
    val targetBg = state.siteThemeColor.takeIf { state.pageError == null } ?: defaultSurface
    val animatedBgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (colorJumps || colorArrives) snap() else tween(300),
        label = "browserThemeColor",
    )
    // The animation answers a frame late, and a page switch has no frame to
    // spare: the plate would go back to the old page's color for a moment.
    val shownBgColor = if (colorJumps || colorArrives) targetBg else animatedBgColor

    // A loaded page steps back behind the address sheet while the address is
    // edited: a dimmed card with round corners, the tab switcher's fog behind
    // it. A new page has nothing to step back, so it stays put.
    val pageRecedes = state.isAddressFocused && state.readerArticle == null &&
        !session.isBlank(state)
    val recede by animateFloatAsState(
        targetValue = if (pageRecedes) 1f else 0f,
        animationSpec = tween(if (rememberReducedMotion()) 0 else BarMorphMs),
        label = "pageRecede",
    )
    // A new page has nothing loaded in it yet: it wears the tab switcher's fog
    // instead of a blank white sheet, until something loads in it. A private
    // page keeps its own dark look.
    val showsEmptyPage = !session.isPrivate && session.isBlank(state)

    // Minimal controls drop the page's upper row: only the dock stays. The
    // standalone browser ends on its Close and has no menu to hold the row, so
    // the setting is ignored there. An empty new tab keeps the bar, and while
    // the address is edited the composer takes the upper slot as always.
    // A locked private page shows only the dock too: nothing of its address.
    val hidesTopBar = locked || (
        minimalChrome &&
            LocalSpacesDrawer.current != null &&
            effectiveUrl.isNotEmpty() &&
            !state.isAddressFocused
        )

    // The bar stays put while a sheet, a reader, the find bar or a banner is up.
    // A long-pressed link's card takes the screen: the bar folds away while
    // the card grows, and comes back when it goes.
    val linkPeekShowing = pages.peek != null && pages.peekOrigin is PeekOrigin.Link
    val barVisible = !linkPeekShowing && (
        !barHidden ||
            state.isAddressFocused ||
            state.menuExpanded ||
            state.showPinBanner ||
            state.notice != null ||
            downloadTasks.isNotEmpty() ||
            state.findVisible ||
            state.readerArticle != null ||
            state.pageError != null
        )

    // Scrolled away in standard mode the bar does not leave: it shrinks into
    // the pill (see `MiniBrowserBar`'s `minimized`). Minimal mode, the find
    // bar and a link's peek card still put it away outright.
    val barMinimized = !barVisible && !linkPeekShowing && !hidesTopBar &&
        !state.findVisible && effectiveUrl.isNotEmpty()
    val chromeShown = barVisible || barMinimized

    // The page right above the bar is read while it is the page: not while
    // the bar is away, nor under the menu's scrim or the receded address
    // card. A private page's pixels never reach the bar.
    val glowReads = pageVisible && chromeShown && !session.isPrivate && !state.menuExpanded && !state.isAddressFocused
    LaunchedEffect(glowReads, session.isPrivate) {
        glowSampler.enabled = glowReads
        if (session.isPrivate) barGlow.set(null)
    }

    // The page's color as-is, so the browser starts on the app's paper; the
    // plates that sit on it are nudged a touch for contrast.
    val barColor = shownBgColor.nudgedForBar()
    // Whether the page under the status bar is dark, which is what decides the
    // status bar's own glyphs: they sit on the page, not on the chrome.
    val pageIsDark = barColor.luminance() < 0.5f

    // The floating chrome wears the app's own scheme, not the page's. iOS gives
    // it the environment's scheme (`MiniBrowserView.swift`: `.environment(
    // \.colorScheme, privateChrome ? .dark : scheme)`), and only the sheet's
    // presentation background follows the page — so a white page in dark mode
    // keeps a dark dock, and a dark page in light mode keeps a light one
    // (`76-youtube.png`). A private page is dark whatever the system says.
    val ambient = LocalZenColors.current
    val chromeIsDark = session.isPrivate || ambient.isDark
    // The chrome's own ground.
    val chromeSurface = if (session.isPrivate) BackgroundDark else ambient.background

    // The status bar sits on the page, or on the dimmed backdrop while the
    // page steps back for the address; the navigation bar sits on the chrome.
    // Only while the page is on screen: over the tab overview the deck owns the
    // bars. The page never puts back what it found on a change of its own
    // colour, or it would undo the deck's choice under the overview; it does
    // so only when it leaves.
    val view = LocalView.current
    val systemBars = remember(view) {
        (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
    }
    DisposableEffect(systemBars) {
        val lightStatusBars = systemBars?.isAppearanceLightStatusBars
        val lightNavigationBars = systemBars?.isAppearanceLightNavigationBars
        onDispose {
            if (systemBars != null && lightStatusBars != null && lightNavigationBars != null) {
                systemBars.isAppearanceLightStatusBars = lightStatusBars
                systemBars.isAppearanceLightNavigationBars = lightNavigationBars
            }
        }
    }
    // The receded backdrop is always a dark ground.
    val statusOnDark = pageRecedes || pageIsDark
    LaunchedEffect(systemBars, pageVisible, statusOnDark, chromeIsDark) {
        if (systemBars == null || !pageVisible) return@LaunchedEffect
        systemBars.isAppearanceLightStatusBars = !statusOnDark
        systemBars.isAppearanceLightNavigationBars = !chromeIsDark
    }

    // Asking for a language pack: one clear question before about 30 MB comes
    // down. Nothing of the page leaves the phone. Outside the bar's layout, so
    // tucking the bar away does not take the question with it. Only the page on
    // screen asks: a background page's question would cover another page, and
    // the tab overview covers this one until the reader comes back. The reader
    // covers this page too, and so does a fullscreen video, so the question
    // waits until it closes. A locked private page asks once it is open again.
    if (pageVisible &&
        session === pages.active &&
        state.readerArticle == null &&
        !requests.isFullscreen &&
        !locked
    ) {
        (translation as? PageTranslationState.NeedsDownload)?.let { download ->
            // The reader may have marked the site "Never translate" in another
            // page while this automatic question waited: it is withdrawn
            // instead of shown, and confirming it would download nothing.
            LaunchedEffect(translation) { session.translation.revalidateDownloadPrompt() }
            AlertDialog(
                onDismissRequest = { session.translation.cancelDownload() },
                title = { Text(stringResource(R.string.browser_translate_download_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.browser_translate_download_text,
                            translationLanguageName(download.sourceLang),
                            translationLanguageName(download.targetLang),
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { session.translation.confirmDownload() },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.browser_translate_download_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { session.translation.cancelDownload() },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                },
            )
        }
    }

    val navigationBarInset = dockNavigationInset()
    val reservedHeight = if (barMinimized) {
        minimizedBarHeight() + barBottomGap(navigationBarInset)
    } else {
        collapsedBarHeight(hidesTopBar) + barBottomGap(navigationBarInset)
    }
    val reservedBottom by animateDpAsState(
        targetValue = if (chromeShown) reservedHeight else 0.dp,
        // When the bar tucks away the page must take the space in one step.
        // Animating it made the web view grow in slices, with a band of empty
        // bar background left over below it the whole time. Into and out of
        // the pill the ground shrinks with the bar, on the bar's own spring.
        animationSpec = if (chromeShown) MaterialTheme.motionScheme.defaultSpatialSpec() else snap(),
        label = "barReserve",
    )

    val openPages by pages.store.pages.collectAsState()
    val privateTitle = stringResource(R.string.kept_private_tab)
    // The same neighbours the deck shows this page between.
    val switchingOrder by pages.store.switchingOrder.collectAsState()
    val (previousPage, nextPage) = remember(openPages, switchingOrder, session.id) { pages.store.neighbours() }
    // Past the last page there is a new one, as in Safari. Not from a page
    // that is itself still empty.
    val offersNewPage = nextPage == null && effectiveUrl.isNotEmpty()
    // The page and the status bar are one plate here, so it blends from this
    // page's own color into the one the swipe is heading for. No nudge: the
    // background is the app's paper, as in Settings, not a beige version of it.
    val previousPageColor = previousPage?.let { pages.session(it.id) }?.let { peekPageColor(it, defaultSurface) }
    val nextPageColor = nextPage?.let { pages.session(it.id) }?.let { peekPageColor(it, defaultSurface) }
        ?: defaultSurface
    val livePageColor = {
        val moved = pageSwipe.value
        val span = paneWidth + pageGapPx
        val heading = if (moved < 0) nextPageColor else previousPageColor
        if (moved == 0f || span <= 0f || heading == null) {
            shownBgColor
        } else {
            lerp(shownBgColor, heading, (abs(moved) / span).coerceIn(0f, 1f))
        }
    }

    val swipe = PageSwipe(
        offset = { pageSwipe.value },
        span = { paneWidth + pageGapPx },
        previous = previousPage?.let { peekBar(pages, it, lock, privateTitle) },
        next = nextPage?.let { peekBar(pages, it, lock, privateTitle) } ?: if (offersNewPage) PeekBar(null, "") else null,
        onStart = {
            barGesture = true
            pages.beginSwitching()
            pages.prepareNeighbours()
        },
        onDrag = { amount ->
            val next = pageSwipe.value + amount
            val hasTarget = if (next < 0) nextPage != null || offersNewPage else previousPage != null
            // Page and finger move as one. With nothing that way the page
            // gives a little and comes back.
            pageSwipe.snap(if (hasTarget) next else pageSwipe.value + amount * 0.2f)
        },
        onEnd = { velocity ->
            pages.finishSwitching()
            barGestureEnded()
            scope.launch {
                val span = paneWidth + pageGapPx
                val moved = pageSwipe.value
                val leaving = PageSwipeMotion.leaves(moved, velocity, span)
                val target = if (moved < 0) nextPage else previousPage
                if (leaving && (target != null || (moved < 0 && offersNewPage))) {
                    Haptics.perform(context, Haptics.Kind.SELECTION)
                    pageSwipe.animateTo(
                        if (moved < 0) -span else span,
                        PageSpring,
                        initialVelocity = velocity,
                    )
                    colorJumps = true
                    if (target != null) {
                        // No frame between these: the page is already where it
                        // belongs, and with the swipe still applied both pages
                        // would sit off screen.
                        pages.activate(target.id)
                    } else {
                        // A new page has yet to be composed. The old one only
                        // comes off the swipe once it has taken over, its color
                        // included, or it is back on screen for a moment.
                        val arriving = pages.open(null).also(::arrivesInSearch).id
                        while (shownSession.id != arriving) withFrameNanos { }
                        withFrameNanos { }
                    }
                    pageSwipe.snap(0f)
                    withFrameNanos { }
                    withFrameNanos { }
                    colorJumps = false
                } else {
                    pageSwipe.animateTo(0f, PageSpring, initialVelocity = velocity)
                }
            }
        },
    )

    // A link's preview opened in a new tab: the page slides off to the left
    // and the tab comes in from the right, the same as swiping the bar to it,
    // so it is plain that the link is in a tab of its own.
    val slideTarget = pages.slideTarget
    LaunchedEffect(slideTarget) {
        val id = slideTarget ?: return@LaunchedEffect
        if (pages.store.neighbours().second?.id == id && paneWidth > 0) {
            pages.prepareNeighbours()
            Haptics.perform(context, Haptics.Kind.SELECTION)
            pageSwipe.animateTo(-(paneWidth + pageGapPx), PageSpring)
            colorJumps = true
            // No frame between these, as with a swipe to a neighbour: the tab
            // is already composed where it belongs.
            pages.activate(id)
            pageSwipe.snap(0f)
            withFrameNanos { }
            withFrameNanos { }
            colorJumps = false
        } else {
            pages.activate(id)
        }
        pages.finishSwitching()
        // Cleared last: the effect is keyed on it and would stop mid-slide.
        pages.slideTarget = null
    }

    // The dock's plus: the page slides off to the left and a blank one takes
    // its place, the same as swiping the bar past the last page. An empty page
    // needs no new one: its search opens instead.
    val openNewPageFromBar: (NewPageKind) -> Unit = { kind ->
        if (effectiveUrl.isEmpty() && kind == NewPageKind.NORMAL) {
            viewModel.beginAddressEdit()
        } else {
            viewModel.collapseMenu()
            scope.launch {
                Haptics.perform(context, Haptics.Kind.SELECTION)
                // Only past the last page is the blank sheet what slides in;
                // elsewhere the next page would show, so it just appears.
                if (nextPage == null) {
                    pageSwipe.animateTo(-(paneWidth + pageGapPx), PageSpring)
                }
                colorJumps = true
                val arriving = pages.openBlank(kind).also(::arrivesInSearch).id
                while (shownSession.id != arriving) withFrameNanos { }
                withFrameNanos { }
                pageSwipe.snap(0f)
                withFrameNanos { }
                withFrameNanos { }
                colorJumps = false
            }
        }
    }

    // Behind the page: the tab switcher's fog while a new page is still
    // empty, and while a loaded page steps back for the address. Otherwise it
    // is fully transparent and the page's own plate shows.
    val recededBackdrop = Modifier
        .nebelwaldBackground(alpha = { if (showsEmptyPage) 1f else 0f })
        // The page steps back into the dark: one flat ground behind the card,
        // status bar included, so the area above the card, beside it and
        // beside the address panel are all the same colour.
        .drawBehind {
            if (recede > 0f) {
                drawRect(Nebelwald.base(chromeIsDark), alpha = recede)
                drawRect(Color.Black, alpha = recededBackdropScrim(chromeIsDark) * recede)
            }
        }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawRect(livePageColor()) }
            .then(recededBackdrop),
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // A page field keeps the chrome where it is (behind the keys) and
            // gets its own Done control above them, as iOS does.
            val imeVisible = WindowInsets.isImeVisible
            val imeHeight = with(LocalDensity.current) {
                WindowInsets.ime.getBottom(this).toDp()
            }
            // The composer goes back down on the keyboard it came up on.
            val keyboard = WindowInsets.ime
            val density = LocalDensity.current
            var keyboardCarriesBar by remember { mutableStateOf(false) }
            LaunchedEffect(state.isAddressFocused) {
                if (state.isAddressFocused) {
                    keyboardCarriesBar = true
                } else {
                    snapshotFlow { keyboard.getBottom(density) }.first { it == 0 }
                    keyboardCarriesBar = false
                }
            }
            val ridesKeyboard = state.isAddressFocused || keyboardCarriesBar
            Column(Modifier.fillMaxSize()) {
            // Page pane: the page ends where the collapsed bar begins. The open
            // menu draws over the page instead of pushing it up.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { paneWidth = it.width }
                    // The receded card runs on below the pane.
                    .then(if (recede > 0f) Modifier else Modifier.clipToBounds()),
            ) {
                // While the address is edited the page steps back: a dimmed
                // card with round corners, the app's own background behind it.
                // A new page has nothing to step back and stays put.
                val lockedLabel = stringResource(R.string.kept_private_tab)
                val unlockLabel = stringResource(R.string.private_lock_unlock)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // TalkBack reads nothing of a locked page: only its
                        // name, and the unlock as the action.
                        .then(
                            if (locked) {
                                Modifier.clearAndSetSemantics {
                                    contentDescription = lockedLabel
                                    onClick(label = unlockLabel) {
                                        unlockPage()
                                        true
                                    }
                                }
                            } else {
                                Modifier
                            },
                        )
                        .graphicsLayer {
                            if (recede > 0f) {
                                // Shrunk until 12dp stays free on each side,
                                // about the top edge, and a touch down.
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                val margin = 12.dp.toPx()
                                if (size.width > 0f) {
                                    scaleX = 1f - margin * 2f / size.width * recede
                                    scaleY = scaleX
                                }
                                translationY = 6.dp.toPx() * recede
                            }
                        }
                        // The page ends where the bar begins; while it stands
                        // back its plate runs on below it, behind the address
                        // panel and off the screen, so the card never shows a
                        // bottom edge.
                        .drawBehind {
                            if (recede > 0f) {
                                val plate = Rect(0f, size.height - 1f, size.width, size.height * 2f)
                                drawRect(livePageColor(), plate.topLeft, plate.size)
                                drawRect(Color.Black.copy(alpha = RecededCardDim * recede), plate.topLeft, plate.size)
                            }
                        }
                        // Round corners at the top only.
                        .clip(RoundedCornerShape(topStart = 40.dp * recede, topEnd = 40.dp * recede)),
                ) {
                    PageStack(
                        pages = pages,
                        active = session,
                        requests = requests,
                        pageVisible = pageVisible,
                        offset = { pageSwipe.value },
                        gap = pageGapPx,
                        offersNewPage = offersNewPage,
                        blockingSettings = blockingSettings,
                        consentBundle = consentBundle,
                        forceDark = forceDark,
                        forceDarkSchedule = forceDarkSchedule,
                        onActiveScroll = onPageScroll,
                        onActivePageStarted = {
                            barHidden = false
                            scroll.downRun = 0
                            scroll.lastY = 0
                        },
                        onHitLongPress = { menu, at ->
                            val link = menu.link
                            // With previews off the press is the plain link
                            // menu, not the peek card.
                            // One buzz for the press: the WebView's own is off.
                            Haptics.perform(context, Haptics.Kind.LONG_PRESS)
                            if (link != null && linkPreviews) {
                                pages.peekLink(link, session, at)
                            } else {
                                hitMenu = menu
                            }
                        },
                        onPullRefresh = { reloadPage() },
                    )

                    if (state.readerArticle != null) {
                        MiniBrowserReader(
                            article = state.readerArticle!!,
                            onClose = viewModel::closeReader,
                        )
                    }

                    if (session.isPrivate && session.isBlank(state)) {
                        PrivatePageNote()
                    }

                    state.pageError?.let { error ->
                        BrowserErrorPanel(
                            error = error,
                            host = pageHost(state.failedUrl) ?: addressDisplay(state.failedUrl),
                            isLoading = state.isLoading,
                            onRetry = {
                                val target = state.failedUrl
                                if (error == BrowserPageError.CRASHED) viewModel.clearPageError()
                                openAddressTarget(target)
                            },
                            // The reader accepted the site's certificate: this
                            // host is remembered, so the load below and every
                            // later one go through without asking again.
                            onVisitAnyway = onVisitAnyway@{
                                val target = state.failedUrl
                                if (error == BrowserPageError.HTTPS_UNAVAILABLE) {
                                    // The reader chose the plain connection: this
                                    // host loads over HTTP until the app closes.
                                    pageHost(target)?.let(HttpsOnly::allow)
                                    HttpsOnly.downgrade(target)?.let(::openAddressTarget)
                                    return@onVisitAnyway
                                }
                                pageHost(target)?.let { session.permissions.trustCertificate(it) }
                                // The store is the only decision point, but
                                // Chromium keeps its own table of accepted
                                // certificates per WebView and would let an
                                // earlier one - the certificate just replaced
                                // among them - through without asking again.
                                // The table names no host, so clearing it is
                                // the whole view: the next challenge for every
                                // host comes back to the store, which answers
                                // for exactly this host and certificate.
                                session.webView?.clearSslPreferences()
                                openAddressTarget(target)
                            },
                        )
                    }

                    // The card itself dims as it steps back; the backdrop
                    // around it has its own, deeper shade.
                    if (recede > 0f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    drawRect(Color.Black, alpha = RecededCardDim * recede)
                                },
                        )
                    }

                    if (locked && showsLockCover) {
                        val cardBandMinimal = minimalChrome &&
                            LocalSpacesDrawer.current != null &&
                            effectiveUrl.isNotEmpty()
                        val coverPadding = with(LocalDensity.current) {
                            PaddingValues(
                                top = WindowInsets.statusBars.getTop(this).toDp(),
                                // The same band the card is cut by, so the eyes
                                // stand where they stood on the card.
                                bottom = pageBottomBand(dockNavigationInset(), cardBandMinimal),
                            )
                        }
                        // Nothing reaches the page under the cover: no scroll,
                        // no tap, no long press on a link. A layer of its own
                        // below the cover, so the Unlock button's taps, drawn
                        // above it, are never cut short.
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent().changes.forEach { it.consume() }
                                        }
                                    }
                                },
                        )
                        PrivatePageCover(
                            contentPadding = coverPadding,
                            onUnlock = unlockPage,
                        )
                    }
                }

                // The receded card takes no touches: a tap ends the edit, as
                // the composer's Cancel does.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (pageRecedes) {
                                Modifier.pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false).consume()
                                        finishAddressEdit()
                                        do {
                                            val event = awaitPointerEvent()
                                            event.changes.forEach { it.consume() }
                                        } while (event.changes.any { it.pressed })
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
                )


                if (state.findVisible) {
                    ZenTheme(darkTheme = chromeIsDark, jumps = colorJumps, systemInk = session.isPrivate) {
                    MiniBrowserFindBar(
                        query = state.findQuery,
                        progress = state.findProgress,
                        barColor = barColor,
                        onQueryChange = viewModel::setFindQuery,
                        onNext = { webView?.findNext(true) },
                        onPrevious = { webView?.findNext(false) },
                        onClose = {
                            webView?.clearMatches()
                            viewModel.closeFind()
                        },
                    )
                    }
                }

                // Deferred Space Pinning Banner (floats above the bar). Fully
                // qualified: the ColumnScope overload would shadow this one.
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.showPinBanner,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp, start = 20.dp, end = 20.dp)
                        .widthIn(max = ZenLayout.MaxContentWidth),
                ) {
                    PinBanner(
                        state = state,
                        allSpaces = allSpaces,
                        context = context,
                        viewModel = viewModel,
                    )
                }

                // Normal-save fallback notice (same banner styling, anchored
                // to the top so it never collides with the destination banner).
                // Keep the last notice while it animates out.
                var shownNotice by remember { mutableStateOf<MiniBrowserViewModel.Notice?>(null) }
                LaunchedEffect(state.notice) {
                    state.notice?.let { shownNotice = it }
                }
                androidx.compose.animation.AnimatedVisibility(
                    // A locked page shows nothing of itself, notices included.
                    visible = state.notice != null && !locked,
                    enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                        .widthIn(max = ZenLayout.MaxContentWidth),
                ) {
                    NoticeBanner(notice = shownNotice)
                }

                // A blocked popup or redirect: a small pill with its action and
                // a close, above the bar. Keep the last one while it animates out.
                var shownActionNotice by remember { mutableStateOf<BrowserActionNotice?>(null) }
                LaunchedEffect(state.actionNotice) {
                    state.actionNotice?.let { shownActionNotice = it }
                }
                val actionNoticeLift = when {
                    state.showPinBanner && downloadTasks.isNotEmpty() -> 128.dp
                    state.showPinBanner || downloadTasks.isNotEmpty() -> 64.dp
                    else -> 0.dp
                }
                // With the bar tucked away the page runs to the screen's edge,
                // so nothing else keeps the pill off the gesture bar: it takes
                // the navigation inset itself. With the bar shown, the bar's own
                // height already covers it.
                val actionNoticeInset = if (barVisible) 0.dp else navigationBarInset
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.actionNotice != null && !locked,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = 16.dp + actionNoticeLift + actionNoticeInset,
                            start = 20.dp,
                            end = 20.dp,
                        )
                        .widthIn(max = ZenLayout.MaxContentWidth),
                ) {
                    BrowserActionNoticeBanner(
                        notice = shownActionNotice,
                        onAction = { viewModel.runActionNotice(shownActionNotice) },
                        onDismiss = viewModel::dismissActionNotice,
                    )
                }

                // The browser's downloads, above the bar. The capsule rides
                // over the pin banner so the two never cover each other.
                val capsuleLift by animateDpAsState(
                    targetValue = if (state.showPinBanner) 64.dp else 0.dp,
                    label = "downloadCapsuleLift",
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = downloadTasks.isNotEmpty(),
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp + capsuleLift, start = 20.dp, end = 20.dp)
                        .widthIn(max = ZenLayout.MaxContentWidth),
                ) {
                    DownloadCapsule(tasks = downloadTasks)
                }

                // The same grip as on the overview's right edge: the spaces
                // are one swipe from an open page too. Not while the page is
                // locked, moving, covered or being searched from.
                val spaces = LocalSpacesDrawer.current
                if (spaces != null && pageVisible && !locked && !state.isAddressFocused &&
                    !state.menuExpanded && !state.findVisible && state.readerArticle == null &&
                    pageSwipe.value == 0f
                ) {
                    DrawerGrip(
                        drawer = spaces,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .zIndex(1f),
                    )
                }
            }

                // The bar's ground: solid, so the page ends above it, with a
                // breath of the page's colours. Its top edge is where the
                // sampler reads the page.
                val glowRowsPx = with(LocalDensity.current) { 3.dp.roundToPx() }
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .height(reservedBottom)
                        .onGloballyPositioned {
                            val b = it.boundsInWindow()
                            glowSampler.setGround(b.left, b.top, b.right, glowRowsPx)
                        }
                        .barGround(barGlow, chromeIsDark),
                )
            }

            // The open menu owns the screen, the page behind it takes
            // no touches, and a touch anywhere outside the bar closes the menu.
            // The sheet's scrim dims the page only: the bars sit above it,
            // untouched, as when the menu is closed.
            val menuScrim by animateFloatAsState(
                targetValue = if (state.menuExpanded) 1f else 0f,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "menuScrim",
            )
            if (menuScrim > 0f) {
                // Over the page only: the bar's ground below stays as bright
                // as its buttons, so the bars read untouched.
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = reservedBottom)
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f * menuScrim)),
                )
            }
            if (state.menuExpanded) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false).consume()
                                viewModel.collapseMenu()
                                // The rest of this touch goes nowhere either.
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                )
            }

            AnimatedVisibility(
                visible = chromeShown,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    // Only the address composer rides the keyboard. A page
                    // field must not push the whole bar up into the page.
                    .then(if (ridesKeyboard) Modifier.imePadding() else Modifier),
            ) {
                ZenTheme(darkTheme = chromeIsDark, jumps = colorJumps, systemInk = session.isPrivate) {
                    CompositionLocalProvider(LocalBarGlow provides barGlow) {
                    MiniBrowserBar(
                        searchHeld = session.holdsSearch,
                        minimized = barMinimized,
                        onExpand = {
                            barHidden = false
                            scroll.downRun = 0
                        },
                        state = state,
                        viewModel = viewModel,
                        signedIn = signedIn,
                        hidesTopBar = hidesTopBar,
                        beforeMenu = { open ->
                            val activity = context.fragmentActivity()
                            if (!locked) {
                                open()
                            } else if (activity != null) {
                                scope.launch {
                                    if (unlockFront(activity, pages, session)) open()
                                }
                            }
                        },
                        onNewPage = openNewPageFromBar,
                        canReturnToOpener = pages.canReturnToOpener(session.id),
                        onReturnToOpener = { pages.close(session.id) },
                        swipe = swipe,
                        effectiveUrl = effectiveUrl,
                        addressText = state.addressText,
                        onAddressTextChange = viewModel::onAddressTextChange,
                        focusRequester = focusRequester,
                        ridesKeyboard = ridesKeyboard,
                        onAddressFocusedChange = viewModel::onAddressFocusChange,
                        onBeginAddressEdit = { if (!barGesture) viewModel.beginAddressEdit() },
                        onCancelAddressEdit = {
                            AddressEditClose.run(
                                hideKeyboard = ::hideAddressKeyboard,
                                then = {
                                    viewModel.endAddressEdit()
                                    focusManager.clearFocus()
                                },
                            )
                        },
                        onSubmitAddress = { input ->
                            val target = viewModel.submitAddress(input)
                            addressSubmitted = target.isNotEmpty()
                            openAddressTarget(target)
                            finishAddressEdit()
                        },
                        isPrivate = session.isPrivate.takeIf {
                            PrivateBrowsing.isSupported && session.isBlank(state)
                        },
                        onTogglePrivate = { pages.setPrivate(session, !session.isPrivate) },
                        permissions = session.permissions,
                        translationRules = session.translationRules,
                        onPickSuggestion = { suggestion ->
                            val target = viewModel.selectSuggestion(suggestion)
                            addressSubmitted = target.isNotEmpty()
                            openAddressTarget(target)
                            finishAddressEdit()
                        },
                        onPickVisit = { visit ->
                            val target = viewModel.selectVisit(visit)
                            addressSubmitted = target.isNotEmpty()
                            openAddressTarget(target)
                            finishAddressEdit()
                        },
                        onClearAddressScope = viewModel::clearAddressScope,
                        onAcceptSite = viewModel::acceptSiteOffer,
                        onPickSpace = { row ->
                            viewModel.selectCommand()
                            addressSubmitted = true
                            finishAddressEdit()
                            row.command?.toIntOrNull()?.let(onSelectSpace)
                            spacesDrawer?.open()
                        },
                        // A private page shows none: they belong to the normal profile.
                        essentials = if (session.isPrivate) emptyList() else essentials,
                        onOpenEssential = { url ->
                            val target = viewModel.submitAddress(url)
                            addressSubmitted = target.isNotEmpty()
                            openAddressTarget(target)
                            finishAddressEdit()
                        },
                        onRemoveEssential = { essential ->
                            essential.customId?.let { SearchEssentialsStore.removeCustom(context, it) }
                        },
                        canAddEssential = essentialsState.acceptsAdditions(signedIn) &&
                            !session.isPrivate &&
                            state.pageError == null &&
                            (effectiveUrl.startsWith("https://") || effectiveUrl.startsWith("http://")),
                        isEssential = essentialsState.containsCustom(effectiveUrl),
                        essentialsFull = essentialsState.isFull,
                        onToggleEssential = {
                            Haptics.perform(context, Haptics.Kind.SELECTION)
                            if (essentialsState.containsCustom(effectiveUrl)) {
                                SearchEssentialsStore.removeCustomUrl(context, effectiveUrl)
                            } else {
                                SearchEssentialsStore.addCustom(context, effectiveUrl, state.currentTitle)
                            }
                        },
                        // A page that failed to load has nothing worth pinning.
                        canPin = signedIn && allSpaces.isNotEmpty() && state.pageError == null,
                        pinAvailable = signedIn && allSpaces.isNotEmpty(),
                        onBack = { goBackPastError(webView, state, viewModel) },
                        onForward = { webView?.goForward() },
                        onReload = { reloadPage() },
                        onStop = { webView?.stopLoading() },
                        onHardReload = { reloadPage(bypassCache = true) },
                        onReloadWithoutBlocking = {
                            // A failed load has no page to show unblocked, and
                            // an empty page has nothing loaded yet.
                            if (state.pageError == null && state.currentUrl.isNotEmpty() && effectiveUrl.isNotEmpty()) {
                                // The page is loaded once as the site made it.
                                // Blocking comes back on by itself when the
                                // page is left: the blocker forgets the
                                // original page at the next site's start.
                                blocker.restoreOriginal(effectiveUrl)
                                viewModel.onShowingOriginalChange(true)
                                session.blockingReload++
                            }
                        },
                        onCopyLink = {
                            if (effectiveUrl.isNotEmpty()) {
                                copyLink(context, effectiveUrl)
                                viewModel.confirmCopied()
                            }
                        },
                        onFind = {
                            viewModel.openFind()
                            // A match can be anywhere on the page: a run that
                            // is going translates all of it now.
                            session.translation.findInPageOpened()
                        },
                        onShare = openShareSheet,
                        onOpenDownloads = onOpenDownloads,
                        onPin = {
                            Haptics.perform(context, Haptics.Kind.CONFIRM)
                            viewModel.triggerPinBanner()
                        },
                        blockingSettings = blockingSettings,
                        blockingHost = pageHost(effectiveUrl),
                        onSiteBlockingChange = { category, on ->
                            pageHost(effectiveUrl)?.let { host ->
                                ContentBlocking.update(blockingSettings.withSite(category, host, on))
                                // The page reloads so the new switches apply.
                                session.blockingReload++
                            }
                        },
                        onAdsTrackersChange = { on ->
                            pageHost(effectiveUrl)?.let { host ->
                                // Only the categories Settings has on are the
                                // site's to turn off; a category off in
                                // Settings is never turned on from here.
                                var updated = blockingSettings
                                if (blockingSettings.isOn(BlockCategory.ADS)) {
                                    updated = updated.withSite(BlockCategory.ADS, host, on)
                                }
                                if (blockingSettings.isOn(BlockCategory.TRACKERS)) {
                                    updated = updated.withSite(BlockCategory.TRACKERS, host, on)
                                }
                                ContentBlocking.update(updated)
                                // Blocking is back on for this page before it
                                // reloads: the switch must never read On while
                                // the page is still the unblocked copy.
                                blocker.blockAgain()
                                viewModel.onShowingOriginalChange(false)
                                // The page reloads so the new switches apply.
                                session.blockingReload++
                            }
                        },
                        translation = translation,
                        canTranslatePage = canTranslatePage,
                        onTranslateRow = {
                            // The menu closes like the reader row's does.
                            viewModel.collapseMenu()
                            if (translation.isBusy || translation is PageTranslationState.Translated) {
                                session.translation.showOriginal()
                            } else {
                                session.translation.translate()
                            }
                        },
                        onTranslationRuleChange = { rule ->
                            // Site settings can name the address of a load that
                            // failed while the page still shows the document
                            // before it. Only a rule for the site the page
                            // really shows may act on the page, and end its
                            // memory; the failed site's rule is just saved.
                            // The settings and the document are compared under
                            // the rule's own key, the way rules are stored:
                            // `www.` and case never split one site in two.
                            val shownKey = pageHost(effectiveUrl)?.let(::siteTranslationKey)
                            val documentKey = session.translation.documentSite?.let(::siteTranslationKey)
                            if (shownKey != null && shownKey == documentKey) {
                                // A site the reader said "Never" to is not this
                                // tab's to translate by itself any more.
                                session.translation.siteRuleChanged(rule)
                                // A rule the reader picked acts on the open page
                                // at once, the same calls the translate row makes.
                                when (siteRuleAction(rule, translation)) {
                                    SiteRuleAction.TRANSLATE -> session.translation.translateFromRule()
                                    SiteRuleAction.SHOW_ORIGINAL -> session.translation.showOriginal()
                                    SiteRuleAction.NONE -> Unit
                                }
                            }
                        },
                        barColor = barColor,
                        onControlsTop = glowSampler::setControlsTop,
                    )
                    }
                }
            }

            if (imeVisible && !ridesKeyboard) {
                PageKeyboardDone(
                    bottomInset = imeHeight + 12.dp,
                    onClick = {
                        webView?.evaluateJavascript(
                            "document.activeElement && document.activeElement.blur()",
                            null,
                        )
                        val keyboard = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        keyboard?.hideSoftInputFromWindow(webView?.windowToken, 0)
                    },
                )
            }
        }
    }

    hitMenu?.let { menu ->
        // The image actions, shared by both menus: a link that wraps an image
        // offers them below the link's own group.
        val saveImage: () -> Unit = {
            hitMenu = null
            val image = menu.image
            val view = webView
            if (image != null && view != null) {
                // Chosen by the reader, so it goes straight to Downloads with
                // the same notices a page's own download gets.
                requests.forSession(session).download(
                    view,
                    BrowserDownload(
                        url = image,
                        userAgent = view.settings.userAgentString,
                        contentDisposition = null,
                        mimeType = null,
                        referer = downloadReferrer(effectiveUrl, image),
                        cookies = if (session.isPrivate) PrivateBrowsing.cookies(view) else null,
                    ),
                )
            }
        }
        val openImageInNewPage: () -> Unit = {
            hitMenu = null
            menu.image?.let { image ->
                pages.capture(session)
                pages.open(image, openerId = session.id)
            }
        }
        val copyImage: () -> Unit = {
            hitMenu = null
            menu.image?.let { copyLink(context, it) }
        }

        if (menu.link != null) {
            // Link previews are off: the plain link menu stands in for the
            // peek card, with the link's own actions.
            val link = menu.link
            // A web link another app claims (an app link) offers that app, but
            // only when the reader asks for it from this menu. From Android 11
            // on the system finds the app when asked to open it, so every web
            // link offers it; a link no app takes says so then.
            val canOpenInApp = remember(link) {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ||
                    nonBrowserApp(context, Uri.parse(link)) != null
            }
            LinkMenu(
                menu = menu,
                canOpenInApp = canOpenInApp,
                onOpenInApp = {
                    hitMenu = null
                    if (!openURLInApp(context, Uri.parse(link))) viewModel.onLinkUnavailable()
                },
                onOpenInNewPage = {
                    hitMenu = null
                    pages.capture(session)
                    pages.open(link, openerId = session.id)
                },
                onShare = {
                    hitMenu = null
                    shareUrl(context, link, "")
                },
                // A link that wraps an image offers the image's actions below
                // its own, as the same press does with previews on.
                onSaveImage = saveImage,
                onOpenImageInNewPage = openImageInNewPage,
                onCopyImage = copyImage,
                onDismiss = { hitMenu = null },
            )
        } else {
            // An image without a link: only its own actions.
            ImageMenu(
                menu = menu,
                onSaveImage = saveImage,
                onOpenImageInNewPage = openImageInNewPage,
                onCopyImage = copyImage,
                onDismiss = { hitMenu = null },
            )
        }
    }

    // The page's title, where it goes, and one check to save or move it.
    BrowserBookmarkSheetHost(viewModel, locked)

    qrTarget?.let { target ->
        QrCodeSheet(url = target.first, title = target.second, onDismiss = { qrTarget = null })
    }

    // Keep the find bar's matches in sync with the query.
    LaunchedEffect(state.findVisible, state.findQuery) {
        if (!state.findVisible) return@LaunchedEffect
        if (state.findQuery.isEmpty()) {
            webView?.clearMatches()
            viewModel.setFindProgress(null)
        } else {
            webView?.findAllAsync(state.findQuery)
        }
    }
}

// MARK: - Pages

/**
 * Pages settle on this. It ends once they stop visibly moving: the spring's
 * own threshold keeps it going for half a second after that, with the bar
 * waiting on it.
 */
private val PageSpring = spring<Float>(stiffness = 500f, visibilityThreshold = 3f)

/** The plate color a page brings with it. */
private fun peekColor(session: PageSession, surface: Color): Color {
    val state = session.viewModel.state.value
    return (state.siteThemeColor.takeIf { state.pageError == null } ?: surface).nudgedForBar()
}

/** The same color with no nudge, for the background the page sits on. */
private fun peekPageColor(session: PageSession, surface: Color): Color {
    val state = session.viewModel.state.value
    return state.siteThemeColor.takeIf { state.pageError == null } ?: surface
}

private fun peekBar(
    pages: BrowserPages,
    page: OpenPage,
    lock: PrivateTabLock.State,
    privateTitle: String,
): PeekBar {
    // A locked private page keeps its address to itself as it slides in.
    if (lock.isLocked(page.privateProfile?.let { page.id })) return PeekBar(url = "", title = privateTitle)
    val state = pages.session(page.id)?.viewModel?.state?.value
    return PeekBar(
        url = page.url,
        title = page.title,
        canGoBack = state?.canGoBack == true || page.openerId != null,
        canGoForward = state?.canGoForward == true,
    )
}

/**
 * Every live page's WebView, one above the other. The page on screen sits in
 * place and its neighbours right beside it, so a swipe moves real pages. They
 * all stay in the same composition: finishing a swipe only changes who sits
 * where, so a page never reloads and nothing flashes.
 */
@Composable
private fun PageStack(
    pages: BrowserPages,
    active: PageSession,
    /** The screen's page requests, shared with the long-press menu outside the stack. */
    requests: BrowserPageRequests,
    /** The page itself is on screen, not covered by the tab overview. */
    pageVisible: Boolean,
    offset: () -> Float,
    gap: Float,
    offersNewPage: Boolean,
    blockingSettings: ContentBlockingSettings,
    consentBundle: String?,
    forceDark: Boolean,
    forceDarkSchedule: ForceDarkSchedule,
    onActiveScroll: (scrollY: Int, userDriven: Boolean) -> Unit,
    onActivePageStarted: () -> Unit,
    onHitLongPress: (BrowserHitMenu, Offset?) -> Unit,
    onPullRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val openPages by pages.store.pages.collectAsState()
    val switchingOrder by pages.store.switchingOrder.collectAsState()
    val lock by PrivateTabLock.state.collectAsState()
    val (previous, next) = remember(openPages, switchingOrder, active.id) { pages.store.neighbours() }
    val previousId = previous?.id
    val nextId = next?.id
    val currentActive by rememberUpdatedState(active)
    // A locked page's questions wait until it is open again.
    BrowserPromptDialogs(active.takeUnless { lock.isLocked(it.privateLockId) }, requests)
    // A video on the whole display takes Back first. Composed here, inside the
    // screen's later part, so it outranks the browser's own back handling.
    // While the spaces are open, Back is theirs.
    BackHandler(enabled = requests.isFullscreen && LocalSpacesDrawer.current?.isOpen != true) {
        requests.exitFullscreen()
    }
    // While that video plays, leaving the app may enter Picture in Picture.
    // Never for a private page while the lock is on: a PiP window is the
    // system's, above any cover, and would keep showing the video.
    val pipAllowed = !(lock.enabled && active.isPrivate)
    LaunchedEffect(requests.isFullscreen, pipAllowed) {
        PictureInPicture.fullscreenChanged(requests.isFullscreen && pipAllowed)
    }
    DisposableEffect(Unit) {
        // The screen leaving ends the video's full screen with it.
        onDispose { PictureInPicture.fullscreenChanged(false) }
    }
    val pageCorners = RoundedCornerShape(28.dp)

    // What waits past the last page: the tab switcher's fog, the same a new
    // tab shows once it is there, so pulling one in is no colour change (iOS
    // `newPagePeek`). It grows up as the finger pulls it in.
    if (offersNewPage) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val step = size.width + gap
                    val progress = (-offset() / step).coerceIn(0f, 1f)
                    scaleX = 0.9f + 0.1f * progress
                    scaleY = scaleX
                    translationX = (1f - progress) * size.width * 0.3f
                    alpha = if (offset() < 0f) 0.45f + 0.55f * progress else 0f
                    shape = pageCorners
                    clip = true
                }
                // Drifts only while it is pulled in; hidden, it costs no frames.
                .nebelwaldBackground(drifts = { offset() < 0f }),
        )
    }

    for (session in pages.live) {
        key(session.id) {
            // The download question is only shown on the page on screen: the
            // active page stays composed behind the tab overview, so being the
            // active tab is not enough while something covers it.
            SideEffect { session.onScreen = pageVisible && session.id == active.id }
            val viewModel = session.viewModel
            val state by viewModel.state.collectAsState()
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val step = size.width + gap
                        translationX = when (session.id) {
                            active.id -> offset()
                            previousId -> offset() - step
                            nextId -> offset() + step
                            // Kept alive, out of sight.
                            else -> size.width * 3
                        }
                        // Rounded like the screen while it slides off towards a new page.
                        val leaving = offersNewPage && session.id == active.id && offset() < 0f
                        shape = if (leaving) pageCorners else RectangleShape
                        clip = leaving
                    },
            ) {
                if (session !== active) {
                    session.shot?.let { shot ->
                        Image(
                            bitmap = shot,
                            contentDescription = null,
                            contentScale = ContentScale.FillWidth,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                // A locked private page beside this one shows nothing of its
                // site while it slides in: only its dark surface.
                val neighbourLocked = session !== active && lock.isLocked(session.privateLockId)
                key(session.webViewGeneration) {
                    MiniBrowserWebView(
                        privateProfile = session.privateProfile,
                        privateLockId = session.privateLockId,
                        certificateExceptions = session.permissions,
                        // After a crash it waits for Reload instead.
                        initialUrl = if (state.pageError == BrowserPageError.CRASHED) {
                            null
                        } else {
                            state.currentUrl.ifEmpty { session.startUrl }.ifEmpty { null }
                        },
                        isAddressFocused = state.isAddressFocused,
                        desktopSite = state.requestsDesktopSite,
                        pageZoom = state.pageZoom,
                        pageThemeColor = state.siteThemeColor,
                        savedHistory = { pages.takeHistory(session) },
                        takePopup = { session.pendingPopup.also { session.pendingPopup = null } },
                        takeWakeLoad = { session.wakeLoad.also { session.wakeLoad = null } },
                        onWebViewCreated = { view ->
                            session.webView = view
                            // A title the page script writes after the load
                            // reaches the bar the same way a load-time one does.
                            session.onLateTitle = { title ->
                                viewModel.onCurrentTitleChange(title)
                                pages.pageTitleChanged(session)
                            }
                        },
                        onWebViewReleased = { view ->
                            session.onLateTitle = null
                            pages.webViewReleased(session, view)
                        },
                        onOpenPopup = { message, appOffer ->
                            pages.capture(session)
                            pages.open(null, openerId = session.id, popup = message, appOffer = appOffer)
                        },
                        onCloseWindow = { pages.close(session.id) },
                        onBlockedPopup = { url ->
                            // "Open anyway" opens it like a window would: a page
                            // of its own, still opened from this one.
                            viewModel.onPopupBlocked(url) {
                                pages.capture(session)
                                pages.open(url, openerId = session.id)
                            }
                        },
                        onBlockedRedirect = { url ->
                            // "Open anyway" sends this page there, as the app's
                            // own load, so the next hop is the page's business.
                            viewModel.onRedirectBlocked(url) {
                                session.webView?.let { view ->
                                    AppLoadClock.mark(view)
                                    view.loadUrl(url)
                                }
                            }
                        },
                        onExternalAppRequested = { appLabel, open ->
                            viewModel.onExternalAppRequested(appLabel, open)
                        },
                        onHitLongPress = onHitLongPress,
                        onPageLoaded = { pages.pageLoaded(session) },
                        onPageDrawn = { session.paintCount++ },
                        onPullRefresh = onPullRefresh,
                        // A sheet, the reader, find or an error panel owns the
                        // gestures over the page, and so does a full-screen video.
                        pullToRefreshEnabled = !state.isAddressFocused &&
                            !state.findVisible &&
                            state.readerArticle == null &&
                            state.pageError == null &&
                            !requests.isFullscreen,
                        onLoadingChange = { loading ->
                            viewModel.onLoadingChange(loading)
                            if (!loading) {
                                session.reloadScroll?.let { position ->
                                    session.reloadScroll = null
                                    // `scrollTo` clamps to the new page height
                                    // itself, so a shorter document is safe.
                                    session.webView?.post { session.webView?.scrollTo(0, position) }
                                }
                                if (session === currentActive) pages.capture(session)
                            }
                        },
                        onSiteThemeColorChange = viewModel::onSiteThemeColorChange,
                        onCurrentUrlChange = { url ->
                            viewModel.onCurrentUrlChange(url)
                            pages.pageAddressChanged(session)
                        },
                        onCanGoBackChange = viewModel::onCanGoBackChange,
                        onCanGoForwardChange = viewModel::onCanGoForwardChange,
                        onTextInputChange = viewModel::onAddressTextChange,
                        onTitleChange = { title ->
                            viewModel.onCurrentTitleChange(title)
                            pages.pageTitleChanged(session)
                        },
                        onProgressChange = viewModel::onProgressChange,
                        onPageStarted = {
                            // A load started is not a document yet: a failed one
                            // leaves the page before it on screen when the reader
                            // goes back, so its translation ends at the commit
                            // (see `onDocumentCommitted`), not here.
                            viewModel.onShowingOriginalChange(session.blocker.showingOriginal)
                            viewModel.clearPageError()
                            if (session === currentActive) onActivePageStarted()
                        },
                        onDocumentCommitted = { loadedUnderCertificateException ->
                            // A certificate the reader went past loaded this
                            // document: the bar keeps saying so only for it.
                            viewModel.onDocumentCommitted(loadedUnderCertificateException)
                            // A new document took the page: the old translation
                            // went with it. A document of another site ends the
                            // tab's memory of translating the last one too.
                            session.translation.reset(host = session.webView?.url?.let { pageHost(it) })
                        },
                        onLoadFailed = viewModel::onPageLoadFailed,
                        onRendererGone = { url ->
                            viewModel.onPageLoadFailed(BrowserPageError.CRASHED, url ?: state.currentUrl)
                            viewModel.onLoadingChange(false)
                            // The page's own files went with its renderer.
                            requests.pageLeft(session.id)
                            // Still this session's view, so its document is the
                            // one that died: the translator ends with it.
                            pages.rendererGone(session)
                        },
                        onLinkUnavailable = viewModel::onLinkUnavailable,
                        requests = remember(session.id) { requests.forSession(session) },
                        onScrollChange = { scrollY, userDriven ->
                            if (session === currentActive) onActiveScroll(scrollY, userDriven)
                        },
                        onFindResult = { current, total ->
                            viewModel.setFindProgress(if (total > 0) "$current/$total" else null)
                        },
                        blocker = session.blocker,
                        consentBundle = consentBundle,
                        blockingSettings = blockingSettings,
                        blockingReload = session.blockingReload,
                        forceDark = forceDark,
                        forceDarkSchedule = forceDarkSchedule,
                        // The page script's work: texts to translate, the end
                        // of the first paint, or a new address inside the same
                        // document. Only a live run takes them, and only once
                        // the payload checks out.
                        onTranslationMessage = { message ->
                            when (val parsed = parsePageTranslationMessage(message)) {
                                is PageTranslationMessage.Translate -> session.translation.translateRequest(
                                    parsed.run,
                                    parsed.request,
                                    parsed.texts,
                                )
                                is PageTranslationMessage.Ready -> session.translation.translationReady(
                                    parsed.run,
                                    parsed.translated,
                                    parsed.failed,
                                )
                                is PageTranslationMessage.Route -> {
                                    // The rule is read for the address the view
                                    // really shows, never the one page code put
                                    // in its message.
                                    val currentUrl = session.webView?.url
                                    session.translation.routeChanged(
                                        currentUrl?.let { autoTranslationTrigger(context, session, it) },
                                        allowDownloadPrompt = pageVisible && pages.active === session,
                                    )
                                }
                                null -> Unit
                            }
                        },
                        // A finished document may be translated on its own; a
                        // route inside it may tell the translator to look again.
                        // A page the reader is not looking at waits until its
                        // tab comes on screen: only that page may translate on
                        // its own, and only it can show the download question.
                        // The tab overview and the reader cover this page too.
                        onDocumentLoaded = { url ->
                            autoTranslationTrigger(context, session, url)?.let { trigger ->
                                session.translation.autoTranslate(
                                    allowDownloadPrompt = pageVisible && pages.active === session,
                                    trigger = trigger,
                                )
                            }
                        },
                        onRouteChange = { url ->
                            session.translation.routeChanged(
                                autoTranslationTrigger(context, session, url),
                                allowDownloadPrompt = pageVisible && pages.active === session,
                            )
                        },
                    )
                }
                if (neighbourLocked) {
                    Box(Modifier.fillMaxSize().background(PrivatePageDark))
                }
            }
        }
    }
}

// MARK: - Page keyboard

/**
 * What translates the page now at [url] without the reader asking, if anything
 * does: a web page, the site's own rule ("Always" or "Never translate"), the
 * switch in Settings, or the site this tab translated already. Without the
 * message listener the page script cannot report back, so nothing is translated
 * at all.
 */
private fun autoTranslationTrigger(
    context: Context,
    session: PageSession,
    url: String,
): PageTranslationTrigger? {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return null
    val host = pageHost(url) ?: return null
    return session.translation.autoTrigger(
        rule = session.translationRules.rule(host),
        autoEnabled = TranslationSettings.autoEnabled(context),
        url = url,
    )
}

/** Above the keys while a page's own field is focused: the way out of the
 *  page keyboard, since Android has no input accessory of its own. */
@Composable
private fun BoxScope.PageKeyboardDone(
    bottomInset: Dp,
    onClick: () -> Unit,
) {
    val zen = LocalZenColors.current
    FilledTonalIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = zen.lift,
            contentColor = zen.ink,
        ),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 20.dp, bottom = bottomInset)
            .size(44.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = stringResource(R.string.common_done),
            modifier = Modifier.size(20.dp),
        )
    }
}

// MARK: - Pin banner

@Composable
private fun PinBanner(
    state: MiniBrowserViewModel.State,
    allSpaces: List<ZenSpaces.ZenSpace>,
    context: Context,
    viewModel: MiniBrowserViewModel,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (viewModel.allowsNormalTabs) {
                    // The same control as the share sheet: the round pin/tab
                    // menu opens the per-save choice.
                    SaveKindMenuButton(
                        selected = state.saveKind,
                        onSelect = viewModel::selectPinSaveKind,
                        onMenuWillOpen = viewModel::onMenuWillOpen,
                        onMenuDidDismiss = viewModel::onMenuDidDismiss,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = stringResource(
                        if (state.saveKind == de.kjell.zencompanion.data.SaveKind.NORMAL) {
                            R.string.browser_normal
                        } else {
                            R.string.browser_pinned
                        },
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.width(12.dp))

            VerticalDivider(
                modifier = Modifier
                    .height(20.dp)
                    .width(1.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )

            Spacer(Modifier.width(8.dp))

            PinDestinationPicker(
                spaces = allSpaces,
                selected = state.pinnedDestination,
                isSpaceMenuOpen = state.isSpaceMenuOpen,
                isFolderMenuOpen = state.isFolderMenuOpen,
                onSelect = { destination ->
                    Haptics.perform(context, Haptics.Kind.SELECTION)
                    viewModel.changePinDestination(destination)
                },
                onSpaceMenuOpenChange = viewModel::onSpaceMenuOpenChange,
                onFolderMenuOpenChange = viewModel::onFolderMenuOpenChange,
                onMenuWillOpen = viewModel::onMenuWillOpen,
                onMenuDidDismiss = viewModel::onMenuDidDismiss,
                hideFolders = state.hideFolders,
            )
        }
    }
}

@Composable
internal fun NoticeBanner(notice: MiniBrowserViewModel.Notice?) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = listOfNotNull(
                    notice?.message?.let { stringResource(it) },
                    notice?.detail?.let { stringResource(it) },
                ).joinToString(" "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * A short notice with one action, such as a blocked popup's "Open anyway".
 * Small and unobtrusive, like the other browser chrome notices, and generic
 * enough for a later "Open in Instagram?".
 */
@Composable
internal fun BrowserActionNoticeBanner(
    notice: BrowserActionNotice?,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (notice == null) return
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = notice.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            TextButton(onClick = onAction) {
                Text(
                    text = notice.actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * The browser's downloads: a file still arriving with its bar and its cancel,
 * one waiting for the save screen, or what came of it. It shows on whichever
 * page is in front, wherever the file came from.
 */
@Composable
private fun DownloadCapsule(tasks: List<DownloadTask>) {
    val summary = downloadSummary(tasks) ?: return
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = downloadTitle(summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 240.dp),
                    )
                    val fraction = summary.fraction
                    if (summary.state == DownloadState.Downloading && fraction != null) {
                        Text(
                            text = stringResource(
                                R.string.browser_download_percent,
                                downloadPercent(fraction) ?: 0,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                when (summary.state) {
                    DownloadState.Downloading -> {
                        val fraction = summary.fraction
                        if (fraction == null) {
                            // The server named no size: a bar would be a guess.
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            DownloadBar(fraction)
                        }
                    }
                    is DownloadState.Failed -> Text(
                        text = downloadFailureText(summary.reason),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                    else -> Unit
                }
            }
            if (summary.state == DownloadState.Downloading) {
                IconButton(
                    onClick = { summary.ids.forEach(BrowserDownloadCentre::cancel) },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.browser_download_cancel),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** A thin bar that fills as the bytes arrive. */
@Composable
private fun DownloadBar(fraction: Float) {
    Box(
        modifier = Modifier
            .width(160.dp)
            .height(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)),
        )
    }
}

@Composable
private fun downloadTitle(summary: DownloadSummary): String {
    val single = summary.count == 1
    return when (summary.state) {
        DownloadState.Downloading -> if (single) {
            stringResource(R.string.browser_download_started, summary.name)
        } else {
            stringResource(R.string.browser_download_started_many, summary.count)
        }
        DownloadState.ChoosingLocation -> if (single) {
            stringResource(R.string.browser_download_choose, summary.name)
        } else {
            stringResource(R.string.browser_download_choose_many, summary.count)
        }
        DownloadState.Saved -> if (single) {
            stringResource(R.string.browser_download_finished, summary.name)
        } else {
            stringResource(R.string.browser_download_finished_many, summary.count)
        }
        is DownloadState.Failed -> if (single) {
            stringResource(R.string.browser_download_failed, summary.name)
        } else {
            stringResource(R.string.browser_download_failed_many, summary.count)
        }
    }
}

@Composable
internal fun downloadFailureText(reason: DownloadFailure?): String = when (reason) {
    DownloadFailure.NETWORK -> stringResource(R.string.browser_download_reason_network)
    DownloadFailure.STORAGE -> stringResource(R.string.browser_download_reason_storage)
    DownloadFailure.SAVE, null -> stringResource(R.string.browser_download_reason_save)
}

// MARK: - Find bar

@Composable
private fun MiniBrowserFindBar(
    query: String,
    progress: String?,
    barColor: Color,
    onQueryChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
) {
    val zen = LocalZenColors.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    // The bar is composed each time Find on page opens: put the cursor in the
    // field with the keyboard up, as iOS's system find bar does.
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(zen.background)
            // The step buttons take the platform's 48 dp; half the air above
            // and below them keeps the strip at the height it had at 36 dp.
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 40.dp)
                .background(zen.lift, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = zen.ink),
                cursorBrush = SolidColor(zen.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onSearch = { onNext() }),
                // The find bar's Search is the next match, and a hardware
                // keyboard's Enter is that same key. Answered before the field
                // so both keyboards step through the page alike.
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        val next = submitOnEnter(event.key, event.type == KeyEventType.KeyDown)
                        if (next) onNext()
                        next
                    },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.browser_find_on_page),
                                style = MaterialTheme.typography.bodyLarge,
                                color = zen.ink.copy(alpha = 0.55f),
                            )
                        }
                        inner()
                    }
                },
            )
            if (progress != null) {
                Text(
                    text = progress,
                    style = MaterialTheme.typography.labelMedium,
                    color = zen.ink.copy(alpha = 0.6f),
                )
            }
        }

        FindStep(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.browser_find_previous), onPrevious)
        FindStep(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.browser_find_next), onNext)
        FindStep(Icons.Outlined.Close, stringResource(R.string.common_done), onClose)
    }
}

@Composable
private fun FindStep(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    val zen = LocalZenColors.current
    // Material's icon button keeps the platform's 48 dp touch target around
    // the smaller visible circle.
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(shape = CircleShape),
        modifier = Modifier.size(36.dp),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = Color.Transparent,
            contentColor = zen.ink.copy(alpha = 0.75f),
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** How long the pull-up menu and the share sheet get to leave before a long screenshot. */
private const val OverlayLeaveMillis = 450L

/** Prints the page through the system's print dialog. */
private fun printPage(context: Context, webView: WebView, title: String, url: String) {
    val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val name = title.ifBlank { pageHost(url).orEmpty() }
    manager.print(name, webView.createPrintDocumentAdapter(name), PrintAttributes.Builder().build())
}

/** How dark the page card goes while it stands back for the address. */
private const val RecededCardDim = 0.42f

/** The backdrop behind the receded card: a dark ground in either mode, so
 *  the status bar's glyphs go light on it and the address panel stands off it. */
private fun recededBackdropScrim(dark: Boolean) = if (dark) 0.55f else 0.62f

/**
 * Back on a page behind the error panel. When the failed load never replaced
 * the page underneath, back first shows that page again, as on iOS, instead of
 * stepping history behind a panel that stays painted.
 */
private fun goBackPastError(webView: WebView?, state: MiniBrowserViewModel.State, viewModel: MiniBrowserViewModel) {
    if (state.pageError != null &&
        browserErrorExit(webView?.url, state.failedUrl, webView?.canGoBack() == true) == BrowserErrorExit.REVEAL
    ) {
        viewModel.revealPage(webView?.url.orEmpty())
        return
    }
    webView?.goBack()
}

/**
 * What the browser does for the private tab lock as things change (iOS
 * `PrivateLockEvents`): the tab switcher or another page in front locks the
 * open one; a locked page in front asks for the system prompt by itself once
 * each time it comes there; and while a private page fills the screen, the
 * system's Recents keeps no picture of it.
 */
@Composable
private fun PrivateLockEvents(
    pages: BrowserPages,
    session: PageSession?,
    showOverview: Boolean,
    pageFloats: Boolean,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.fragmentActivity() }
    val lock by PrivateTabLock.state.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val lockId = session?.privateLockId
    // The prompt outlives the effect that starts it: up to Android 10 its PIN
    // screen pauses the app, and that must not throw the answer away.
    val promptScope = rememberCoroutineScope()

    // Landed in the tab switcher: the private page locks. Not while it is
    // still on its way there, so a lock never cuts into that move.
    val overviewSettled = showOverview && !pageFloats
    // On the way to the tab switcher: a prompt for the page goes.
    LaunchedEffect(showOverview) {
        if (showOverview) PrivateTabLock.cancelUnlockPrompt()
    }
    LaunchedEffect(overviewSettled) {
        if (overviewSettled) PrivateTabLock.lock()
    }
    LaunchedEffect(session?.id, lockId) {
        PrivateTabLock.frontPageChanged(lockId)
    }

    // Each lock asks once. Leaving the app locks again, so coming back asks
    // anew; a prompt that only took the app from the front does not.
    var asked by remember { mutableStateOf<String?>(null) }
    val askKey = if (
        lock.isLocked(lockId) && !lock.manual && !showOverview && !pageFloats &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    ) {
        "$lockId-${lock.lockCount}"
    } else {
        null
    }
    LaunchedEffect(askKey) {
        val key = askKey ?: return@LaunchedEffect
        if (key == asked || activity == null) return@LaunchedEffect
        // Locked on the way into Recents, where the app stays resumed: the
        // prompt waits until the app is in front again. Not part of the key,
        // so the prompt's own dialog taking the front cannot call it off.
        PrivateTabLock.state.first { it.inFront }
        asked = key
        // The card has just grown into the page: the prompt comes after.
        delay(250)
        // Leaving the page or the app calls it off (`cancelUnlockPrompt`).
        session?.let { promptScope.launch { unlockFront(activity, pages, it) } }
    }

    // No picture of a private page in Recents while the lock is on.
    val hidesFromRecents = lock.enabled && session?.isPrivate == true && !showOverview
    // A secure window, as Chrome's incognito tabs: Recents opens on the live
    // task, which the screenshot switch alone does not hide.
    DisposableEffect(activity, hidesFromRecents) {
        val window = activity?.window
        if (hidesFromRecents) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (hidesFromRecents) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/**
 * The system prompt for the page in front. Another page that came to the
 * front while it was up does not leave this one open behind it.
 */
private suspend fun unlockFront(activity: FragmentActivity, pages: BrowserPages, session: PageSession): Boolean {
    if (!PrivateTabLock.unlock(activity, session.privateLockId)) return false
    if (pages.active !== session) {
        PrivateTabLock.lock()
        return false
    }
    return true
}
