package photopher.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import photopher.core.appearance.Appearance
import photopher.core.concurrency.AppDispatchers
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.ports.LockJobs
import photopher.core.ports.Clock
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbnailStore
import photopher.core.work.LockState
import photopher.services.album.AlbumChanges
import photopher.services.gone.GoneFiles
import photopher.services.photo.PhotoFactsSource
import photopher.services.photo.PhotoPictures
import photopher.services.photo.PhotoSharing
import photopher.services.review.ImageMarks
import photopher.services.review.LeftOutReview
import photopher.services.settings.Prefs
import photopher.ui.review.LeftOutList
import photopher.ui.review.ReviewState
import kotlinx.coroutines.flow.Flow
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.FolderPicker
import photopher.core.work.LockOutcome
import photopher.services.tracking.FolderAdding
import photopher.services.tracking.FolderNaming
import photopher.services.tracking.FolderStopping
import photopher.services.tracking.FolderTracking
import photopher.ui.albums.AlbumDialog
import photopher.ui.albums.AlbumDialogView
import photopher.ui.albums.AlbumFlow
import photopher.ui.albums.AlbumsState
import photopher.ui.dialogs.AddFolderFlow
import photopher.ui.dialogs.FolderDialog
import photopher.ui.dialogs.FolderDialogView
import photopher.ui.dialogs.FolderPickStep
import photopher.ui.folders.ChangeNameFlow
import photopher.ui.folders.FoldersState
import photopher.ui.folders.StopFolderFlow
import photopher.ui.kit.DialogHost
import photopher.ui.nav.DialogInput
import photopher.ui.fullwindow.FullWindowExplanation
import photopher.ui.fullwindow.FullWindowScreen
import photopher.ui.fullwindow.FullWindowState
import photopher.ui.settings.SettingsState
import photopher.ui.shell.LookForNewPhotosFlow
import photopher.ui.shell.AfterChange
import photopher.services.welcome.WelcomeActions
import photopher.ui.browse.BrowseState
import photopher.ui.browse.ShowByChoice
import photopher.ui.browse.SkiaPreviewDecoder
import photopher.ui.browse.ThumbCache
import photopher.ui.kit.DialogFocus
import photopher.ui.kit.FocusVisibility
import photopher.ui.kit.LocalDialogFocus
import photopher.ui.kit.LocalFocusVisible
import photopher.ui.kit.LocalInputLocked
import photopher.ui.nav.BackInput
import photopher.ui.nav.EnterInDialog
import photopher.ui.nav.KeyRouting
import photopher.ui.nav.NavState
import photopher.ui.nav.PhotoKey
import photopher.ui.nav.Section
import photopher.ui.nav.Where
import photopher.ui.photo.PhotoViewState
import photopher.ui.photo.SkiaPictureConverter
import photopher.ui.nav.RoutedAction
import photopher.ui.select.SelectedPerGroup
import photopher.ui.select.SelectionState
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.GoneOnUse
import photopher.ui.shell.MessagesState
import photopher.ui.shell.MyPhotosScreen
import photopher.ui.shell.SameSpotGuard
import photopher.ui.shell.ShellState
import photopher.ui.shell.ignoresSecondAtSpot
import photopher.ui.shell.inputGate
import photopher.ui.theme.PhotopherTheme
import photopher.ui.theme.Theme
import photopher.ui.welcome.WelcomeScreen
import photopher.ui.welcome.WelcomeState
import java.util.Locale

/**
 * Everything the window content needs, built by the composition root. [viewTarget] is the size the photo view
 * decodes pictures to: the screen's size in pixels, so a picture never needs decoding again when the window changes.
 * [prefs] are the settings, already loaded: My photos opens by the Show by in them.
 * [gone] settles whether the file of a photo or image has gone, when it isn't there.
 * [review] lists and shows the images left out of the photos. [albums] makes and changes albums.
 * [lockJobs] takes the look for new photos.
 * [naming] changes what a chosen folder is called, [stopping] stops using it. [picker] is the computer's folder picker; [outcomes] tells how each lock's work ended, for the messages after it.
 */
data class UiParts(
    val tracking: FolderTracking,
    val adding: FolderAdding,
    val naming: FolderNaming,
    val stopping: FolderStopping,
    val picker: FolderPicker,
    val pathKeys: PathKeyPolicy,
    val welcome: WelcomeActions,
    val lockState: StateFlow<LockState>,
    val lockJobs: LockJobs,
    val outcomes: Flow<LockOutcome>,
    val snapshot: StateFlow<LibrarySnapshot>,
    val previews: ThumbnailStore,
    val dispatchers: AppDispatchers,
    val clock: Clock,
    val startOnWelcome: Boolean,
    val pictures: PhotoPictures,
    val facts: PhotoFactsSource,
    val sharing: PhotoSharing,
    val gone: GoneFiles,
    val viewTarget: TargetSize,
    val prefs: Prefs,
    val review: LeftOutReview,
    val marks: ImageMarks,
    val albums: AlbumChanges,
)

/**
 * The window content: Welcome, or My photos, the albums, Images left out, Folders and Settings with the side bar between them, or an
 * open photo alone in full window mode, in the theme for [appearance], with the open dialog over any of them. It makes the state holders of the screens, feeds the
 * focus-ring rule from key and pointer events, keeps input out while the app is locked, and sends Escape, the mouse's
 * back button, and on a photo the arrows and Ctrl+C, to where the user is.
 *
 * While a dialog is open, Escape and the mouse's back button are its **Cancel** (or **OK**, when that is all it has). Enter presses the button or row with the focus, as Space does; in the
 * name box it presses the main button, and does nothing while that is greyed out. Held down, Enter does one thing only
 * ([EnterInDialog]). The focus stays inside the dialog, so no key or back button acts behind it. When it closes, the
 * focus goes back to the control that opened it, or, when that has gone, to the window. The explanation of full window mode is
 * such a dialog too, but there the left and right arrows step.
 */
@Composable
fun PhotopherApp(parts: UiParts, appearance: Appearance) {
    PhotopherTheme(appearance) { AppContent(parts) }
}

// The pointer event's button (to tell the mouse's back button apart) is still marked experimental.
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppContent(parts: UiParts) {
    val scope = rememberCoroutineScope()
    val screens = remember(parts) { WindowScreenState(parts.startOnWelcome) }
    val shell = remember(parts) { ShellState(parts.lockState, parts.clock, scope) }
    // Made here rather than with My photos, so Escape and the back button, handled at the window root, can reach it.
    val grouping = remember { Grouping(Locale.getDefault()) }
    val nav = remember(parts) { NavState(parts.snapshot, grouping, parts.dispatchers.cpu, scope, parts.prefs.settings.value.showBy) }
    val showBy = remember(parts) { ShowByChoice(parts.prefs, nav, parts.lockState, scope) }
    // The message area and the photo view live for the whole window: a message stays when the user moves on, and
    // the photo view's keys are handled here at the root.
    val messages = remember(parts) { MessagesState() }
    // The add-a-folder flow and the messages after a lock live for the whole window too: an outcome can arrive while
    // the user is anywhere, and the dialog is drawn over the whole window.
    val addFolder = remember(parts) { AddFolderFlow(parts.picker, parts.adding, parts.lockState, scope) }
    val welcome = remember(parts) {
        WelcomeState(parts.tracking, parts.welcome, FolderPickStep(parts.picker, parts.adding), parts.pathKeys, screens::leaveWelcome, scope)
    }
    // One for both screens: the message's Undo can uncover a button of either.
    val doublePress = remember { DoublePressGuard(scope) }
    val goneOnUse = remember(parts) { GoneOnUse(parts.gone, nav, parts.snapshot, grouping, messages, doublePress, parts.dispatchers.cpu, scope) }
    val photoView = remember(parts) {
        PhotoViewState(
            nav, parts.snapshot, grouping, parts.pictures, parts.facts, parts.sharing, goneOnUse, parts.marks, parts.albums,
            SkiaPictureConverter(parts.dispatchers.cpu), messages, doublePress, parts.viewTarget, parts.dispatchers.cpu, scope,
        )
    }
    val after = remember(parts) {
        AfterChange(parts.outcomes, messages, nav, parts.snapshot, grouping, showBy, parts.dispatchers.cpu, scope, photoView::filesChanged)
    }
    val review = remember(parts) {
        ReviewState(
            nav.section, parts.snapshot, parts.review, parts.gone, parts.marks, messages, doublePress, SkiaPictureConverter(parts.dispatchers.cpu), parts.viewTarget, scope,
        )
    }
    val albums = remember(parts) { AlbumsState(parts.snapshot, nav.section, grouping, parts.dispatchers.cpu, scope) }
    val selecting = remember(parts) { SelectionState() }
    val selectedPerGroup = remember(parts) { SelectedPerGroup(selecting.photos, parts.snapshot, grouping, parts.dispatchers.cpu, scope) }
    val albumFlow = remember(parts) { AlbumFlow(parts.albums, albums.list, nav, messages, selecting, doublePress, parts.lockState, scope) }
    val folders = remember(parts) { FoldersState(parts.snapshot, nav.section, grouping, parts.dispatchers.cpu, scope) }
    val changeName = remember(parts) { ChangeNameFlow(parts.naming, parts.snapshot, parts.lockState, scope) }
    val stopFolder = remember(parts) {
        StopFolderFlow(
            parts.stopping, grouping, parts.snapshot, nav.section, parts.lockState, messages, parts.dispatchers.cpu, scope,
            otherDialogOpen = { addFolder.dialog.value != null || changeName.dialog.value != null || albumFlow.dialog.value != null },
        )
    }
    // Every flow with a dialog that can be under way when the button is there.
    val look = remember(parts) {
        LookForNewPhotosFlow(
            parts.lockJobs, parts.snapshot, parts.lockState, nav, selecting, listOf(addFolder, changeName, stopFolder, albumFlow), messages, doublePress, scope,
        )
    }
    val settings = remember(parts) { SettingsState(nav.section, parts.prefs, scope) }
    val fullWindow = remember(parts) { FullWindowState(nav, photoView, parts.prefs, scope) }
    val spots = remember { SameSpotGuard() }
    val focus = remember { FocusVisibility() }
    val rootFocus = remember { FocusRequester() }
    var focusIsInWindow by remember { mutableStateOf(false) }
    val dialogFocus = remember { DialogFocus() }
    val screen by screens.screen.collectAsState()
    val locked by shell.locked.collectAsState()
    val focusVisible by focus.visible.collectAsState()
    val addFolderDialog by addFolder.dialog.collectAsState()
    val changeNameDialog by changeName.dialog.collectAsState()
    val stopFolderDialog by stopFolder.dialog.collectAsState()
    val welcomeDialog by welcome.dialog.collectAsState()
    val albumDialog by albumFlow.dialog.collectAsState()
    val fillsWindow by nav.fullWindow.collectAsState()
    val explaining by fullWindow.explaining.collectAsState()
    val dialog = if (screen == WindowScreen.Welcome) {
        welcomeDialog?.let { OpenDialog(it, welcome::confirmDialog, welcome::dismissDialog) }
    } else {
        // While one is open its scrim covers the buttons that open the others, so there is never more than one.
        addFolderDialog?.let { OpenDialog(it, addFolder::confirm, addFolder::dismiss) }
            ?: changeNameDialog?.let { OpenDialog(it, changeName::confirm, changeName::dismiss) }
            ?: stopFolderDialog?.let { OpenDialog(it, stopFolder::confirm, stopFolder::dismiss) }
            ?: albumDialog?.let { OpenDialog(it, albumFlow) }
            ?: if (fillsWindow && explaining) OpenDialog(fullWindow) else null
    }
    val dialogOpen by rememberUpdatedState(dialog != null)
    // Never while a dialog is open: the focus is in it then, and goes to where it belongs when it closes.
    val focusWindow = remember { { if (!dialogOpen) rootFocus.requestFocus() } }
    LaunchedEffect(Unit) { focusWindow() }
    // Back to the control that opened the dialog; to the root when that has gone, so keys still arrive.
    LaunchedEffect(dialogOpen) { if (!dialogOpen && !dialogFocus.returnToOpener()) rootFocus.requestFocus() }
    val enterInDialog = remember { EnterInDialog() }
    // Going to another level removes the tile or button that had focus, which would leave nothing focused, and
    // then no key (Escape included) would reach the window's handlers: focus goes back to the root instead.
    LaunchedEffect(nav) {
        nav.shown.map { it?.level?.key }.distinctUntilChanged().collect { focusWindow() }
    }
    // The same when the photo view opens or closes (the tile or the Back button goes).
    LaunchedEffect(nav) {
        nav.photo.map { it != null }.distinctUntilChanged().collect { focusWindow() }
    }
    // And when a photo fills the window, or no longer does (the button that did it goes).
    LaunchedEffect(nav) { nav.fullWindow.collect { focusWindow() } }
    // And when the side bar's other place shows.
    LaunchedEffect(nav) { nav.section.collect { focusWindow() } }
    // And when a bar comes or goes with the button that had it. A photo keeps the focus when she started or stopped from it.
    LaunchedEffect(selecting) {
        selecting.photos.map { it != null }.distinctUntilChanged().drop(1).collect {
            withFrameNanos {}
            if (!focusIsInWindow) focusWindow()
        }
    }
    // And when a lock greyed out the button that had it, as the one that started it. Afterwards, as the keys are of use only then.
    LaunchedEffect(locked) {
        if (locked) return@LaunchedEffect
        withFrameNanos {}
        if (!focusIsInWindow) focusWindow()
    }
    // And when a row of Images left out goes, with the button that had it, as its file has gone.
    LaunchedEffect(review) {
        review.list.map { (it as? LeftOutList.Loaded)?.groups?.sumOf { group -> group.rows.size } }.distinctUntilChanged().drop(1).collect {
            withFrameNanos {}
            if (!focusIsInWindow) focusWindow()
        }
    }
    // And when a folder's row goes, with the button that had it, as the folder is no longer used.
    LaunchedEffect(folders) {
        folders.rows.map { rows -> rows?.map { it.folder.id }?.toSet() }.distinctUntilChanged().drop(1).collect {
            withFrameNanos {}
            if (!focusIsInWindow) focusWindow()
        }
    }
    CompositionLocalProvider(LocalInputLocked provides locked, LocalFocusVisible provides focusVisible) {
        Box(
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) focus.onKeyDown(event.key)
                    val open = dialog
                    val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                    when {
                        isEnter && enterInDialog.isUsedUp(open?.shown, goingDown = event.type == KeyEventType.KeyDown) -> true
                        event.type != KeyEventType.KeyDown -> false
                        open != null && routeDialogKey(event, open, dialogFocus.isInNameBox, locked, fullWindow) -> true.also { enterInDialog.taken() }
                        // The focus was lost with a control that was greyed out: no key may start from the window behind.
                        open != null && !dialogFocus.isInDialog -> true.also { dialogFocus.enterDialog() }
                        open != null -> false
                        else -> screen == WindowScreen.MyPhotos && routeKey(event, nav, photoView, fullWindow, selecting, locked)
                    }
                }
                // Sees every press first, before the gate below consumes it.
                .pointerInput(focus) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Press) focus.onPointerPress()
                        }
                    }
                }
                .inputGate(locked)
                .ignoresSecondAtSpot(
                    spots, Theme.spacing.s2, selecting = selecting::isSelecting, fullWindow = nav.fullWindow::value,
                    // Every dialog that a button of a row or page opens belongs here, unless it has a guard of its own: otherwise the
                    // second click of a double-click can press a button in it.
                    folderDialog = { addFolder.dialog.value != null || changeName.dialog.value != null || stopFolder.dialog.value != null || welcome.dialog.value != null },
                )
                // After the gate, so a press it consumed during a lock is seen as consumed here.
                .pointerInput(nav, screen, locked, dialog?.shown) {
                    awaitPointerEventScope {
                        while (true) {
                            // Before anything inside sees it: a name box would keep the press for itself.
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val isBackPress = event.type == PointerEventType.Press && event.button == PointerButton.Back
                            if (!isBackPress || event.changes.any { it.isConsumed }) continue
                            val used = when {
                                dialog != null -> routeInDialog(DialogInput.MOUSE_BACK, dialog, locked, fullWindow)
                                screen == WindowScreen.MyPhotos -> act(
                                    KeyRouting.route(BackInput.MOUSE_BACK, whereIn(nav), locked, selecting.isSelecting), nav, photoView, fullWindow, selecting,
                                )
                                else -> false
                            }
                            if (used) event.changes.forEach { it.consume() }
                        }
                    }
                }
                // Gives the very first key somewhere to land: with nothing focused, key events never reach the handlers above.
                .onFocusChanged { focusIsInWindow = it.hasFocus }
                .focusRequester(rootFocus)
                .focusable(),
        ) {
            CompositionLocalProvider(LocalDialogFocus provides dialogFocus) {
                when (screen) {
                    WindowScreen.Welcome -> WelcomeScreen(welcome)
                    WindowScreen.MyPhotos -> {
                        val browse = remember(parts) { BrowseState(nav.shown, parts.lockState, scope) }
                        val cache = remember(parts) {
                            ThumbCache(parts.previews, SkiaPreviewDecoder(parts.dispatchers.cpu), parts.dispatchers.io)
                        }
                        LaunchedEffect(cache) { cache.followStored() }
                        // Keeps where the side bar's albums and the photo view are scrolled to while a photo fills the window.
                        val besideFullWindow = rememberSaveableStateHolder()
                        if (fillsWindow) {
                            FullWindowScreen(fullWindow, photoView, dialogFocus)
                        } else {
                            besideFullWindow.SaveableStateProvider("screens") {
                                MyPhotosScreen(
                                    shell, look, browse, nav, showBy, cache, photoView, messages, addFolder, after, review, folders, changeName, stopFolder, settings, parts.snapshot, albums, albumFlow,
                                    selecting, selectedPerGroup, doublePress, spots,
                                    onFullWindow = fullWindow::enter,
                                    // As when a dialog closes: the button goes, and keys must still arrive.
                                    onMessagePressed = focusWindow,
                                )
                            }
                        }
                    }
                }
            }
            val folderDialog = if (screen == WindowScreen.Welcome) welcomeDialog else addFolderDialog ?: changeNameDialog ?: stopFolderDialog
            val openAlbumDialog = albumDialog
            if (dialog != null && folderDialog != null) {
                DialogHost(folderDialog, dialogFocus) { FolderDialogView(folderDialog, onMain = dialog.main, onSafe = dialog.safe) }
            } else if (dialog != null && openAlbumDialog != null) {
                DialogHost(openAlbumDialog, dialogFocus) { AlbumDialogView(openAlbumDialog, albumFlow) }
            }
        }
    }
}

/**
 * The open dialog as keys see it: which one is [shown], its [main] button and whether that works now, its [safe] one, and
 * whether the left and right arrows step to another photo ([arrowsStep]) instead of being the dialog's own.
 */
private class OpenDialog(val shown: Any, val main: () -> Unit, val mainEnabled: () -> Boolean, val safe: () -> Unit, val arrowsStep: Boolean = false) {
    constructor(dialog: FolderDialog, main: () -> Unit, safe: () -> Unit) : this(dialog, main, dialog::mainEnabled, safe)

    constructor(dialog: AlbumDialog, flow: AlbumFlow) : this(dialog, flow::confirm, dialog::mainEnabled, flow::dismiss)

    /** The explanation of full window mode. */
    constructor(state: FullWindowState) : this(FullWindowExplanation, state::closeExplanation, { true }, state::closeExplanation, arrowsStep = true)
}

/**
 * Routes a key press while [dialog] is open: Escape, Enter in its name box, and the arrows where they step; true when the
 * key is used up. Anywhere else in the dialog Enter is left to the control with the focus.
 */
private fun routeDialogKey(event: KeyEvent, dialog: OpenDialog, inNameBox: Boolean, locked: Boolean, fullWindow: FullWindowState): Boolean {
    val input = when (event.key) {
        Key.Escape -> DialogInput.ESCAPE
        Key.Enter, Key.NumPadEnter -> if (inNameBox) DialogInput.ENTER else return false
        Key.DirectionLeft -> if (dialog.arrowsStep) DialogInput.LEFT_ARROW else return false
        Key.DirectionRight -> if (dialog.arrowsStep) DialogInput.RIGHT_ARROW else return false
        else -> return false
    }
    routeInDialog(input, dialog, locked, fullWindow)
    // Used up either way: also Enter for a greyed-out main button.
    return true
}

/** Does what [input] means while [dialog] is open; true when that is anything. */
private fun routeInDialog(input: DialogInput, dialog: OpenDialog, locked: Boolean, fullWindow: FullWindowState): Boolean {
    when (KeyRouting.routeInDialog(input, dialog.mainEnabled(), locked, dialog.arrowsStep)) {
        RoutedAction.DialogMain -> dialog.main()
        RoutedAction.DialogSafe -> dialog.safe()
        RoutedAction.Previous -> fullWindow.previousByKey()
        RoutedAction.Next -> fullWindow.nextByKey()
        else -> return false
    }
    return true
}

/** Where the user is, for routing keys. */
private fun whereIn(nav: NavState): Where = when {
    nav.fullWindow.value -> Where.FULL_WINDOW
    nav.photo.value != null -> Where.PHOTO_VIEW
    nav.section.value is Section.LeftOut -> Where.LEFT_OUT_IMAGES
    nav.section.value is Section.Album -> Where.ALBUM
    nav.section.value is Section.Folders -> Where.FOLDERS
    nav.section.value is Section.Settings -> Where.SETTINGS
    nav.atTopLevel -> Where.TOP_LEVEL
    else -> Where.INSIDE_A_GROUP
}

/** Routes a key press after Welcome; true when the key is used up, as one that did something is. */
private fun routeKey(
    event: KeyEvent, nav: NavState, photoView: PhotoViewState, fullWindow: FullWindowState, selecting: SelectionState, locked: Boolean,
): Boolean {
    val where = whereIn(nav)
    val action = when {
        event.key == Key.Escape -> KeyRouting.route(BackInput.ESCAPE, where, locked, selecting.isSelecting)
        event.key == Key.DirectionLeft -> KeyRouting.route(PhotoKey.LEFT_ARROW, where, locked)
        event.key == Key.DirectionRight -> KeyRouting.route(PhotoKey.RIGHT_ARROW, where, locked)
        event.key == Key.C && event.isCtrlPressed -> KeyRouting.route(PhotoKey.CTRL_C, where, locked)
        else -> null
    }
    if (action == null && where == Where.FULL_WINDOW && !locked) {
        fullWindow.dismissNotice()
        // Nothing there takes the focus, so Tab has nowhere to go; it must not leave the window either.
        return event.key == Key.Tab
    }
    return act(action, nav, photoView, fullWindow, selecting)
}

/** Does [action]; true when there was one. */
private fun act(action: RoutedAction?, nav: NavState, photoView: PhotoViewState, fullWindow: FullWindowState, selecting: SelectionState): Boolean {
    val inFullWindow = nav.fullWindow.value
    when (action) {
        RoutedAction.Up -> nav.up()
        RoutedAction.Back -> photoView.back()
        RoutedAction.LeaveFullWindow -> fullWindow.leave()
        RoutedAction.Previous -> if (inFullWindow) fullWindow.previousByKey() else photoView.previous()
        RoutedAction.Next -> if (inFullWindow) fullWindow.nextByKey() else photoView.next()
        RoutedAction.Copy -> photoView.copy()
        RoutedAction.StopSelecting -> selecting.stop()
        // Dialog keys are routed by routeDialogKey, never here.
        RoutedAction.DialogMain, RoutedAction.DialogSafe, null -> return false
    }
    return true
}
