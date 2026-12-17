package photopher.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import kotlinx.coroutines.flow.map
import photopher.core.appearance.Appearance
import photopher.core.concurrency.AppDispatchers
import photopher.core.grouping.Grouping
import photopher.core.grouping.NameOrder
import photopher.core.library.LibrarySnapshot
import photopher.core.ports.Clock
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbnailStore
import photopher.core.work.LockState
import photopher.services.photo.PhotoFactsSource
import photopher.services.photo.PhotoPictures
import photopher.services.photo.PhotoSharing
import photopher.services.tracking.FolderTracking
import photopher.services.welcome.WelcomeActions
import photopher.ui.browse.BrowseState
import photopher.ui.browse.SkiaPreviewDecoder
import photopher.ui.browse.ThumbCache
import photopher.ui.kit.FocusVisibility
import photopher.ui.kit.LocalFocusVisible
import photopher.ui.kit.LocalInputLocked
import photopher.ui.nav.BackInput
import photopher.ui.nav.KeyRouting
import photopher.ui.nav.NavState
import photopher.ui.nav.PhotoKey
import photopher.ui.nav.Where
import photopher.ui.photo.PhotoViewState
import photopher.ui.photo.SkiaPictureConverter
import photopher.ui.nav.RoutedAction
import photopher.ui.shell.MessagesState
import photopher.ui.shell.MyPhotosScreen
import photopher.ui.shell.ShellState
import photopher.ui.shell.inputGate
import photopher.ui.theme.PhotopherTheme
import photopher.ui.welcome.WelcomeScreen
import photopher.ui.welcome.WelcomeState
import java.util.Locale

/**
 * Everything the window content needs, built by the composition root. [viewTarget] is the size the photo view
 * decodes pictures to: the screen's size in pixels, so a picture never needs decoding again when the window changes.
 */
data class UiParts(
    val tracking: FolderTracking,
    val welcome: WelcomeActions,
    val lockState: StateFlow<LockState>,
    val snapshot: StateFlow<LibrarySnapshot>,
    val previews: ThumbnailStore,
    val dispatchers: AppDispatchers,
    val clock: Clock,
    val startOnWelcome: Boolean,
    val pictures: PhotoPictures,
    val facts: PhotoFactsSource,
    val sharing: PhotoSharing,
    val viewTarget: TargetSize,
)

/**
 * The window content: Welcome or My photos, in the theme for [appearance]. It makes the state holders of the
 * screens, feeds the focus-ring rule from key and pointer events, keeps input out while the app is locked, and
 * sends Escape, the mouse's back button, and in the photo view the arrows and Ctrl+C, to where the user is.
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
    val grouping = remember { Grouping(NameOrder.forLocale(Locale.getDefault())) }
    val nav = remember(parts) { NavState(parts.snapshot, grouping, parts.dispatchers.cpu, scope) }
    // The message area and the photo view live for the whole window: a message stays when the user moves on, and
    // the photo view's keys are handled here at the root.
    val messages = remember(parts) { MessagesState() }
    val photoView = remember(parts) {
        PhotoViewState(
            nav, parts.snapshot, grouping, parts.pictures, parts.facts, parts.sharing,
            SkiaPictureConverter(parts.dispatchers.cpu), messages, parts.viewTarget, parts.dispatchers.cpu, scope,
        )
    }
    val focus = remember { FocusVisibility() }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    // Going to another level removes the tile or button that had focus, which would leave nothing focused, and
    // then no key (Escape included) would reach the window's handlers: focus goes back to the root instead.
    LaunchedEffect(nav) {
        nav.shown.map { it?.level?.key }.distinctUntilChanged().collect { rootFocus.requestFocus() }
    }
    // The same when the photo view opens or closes (the tile or the Back button goes).
    LaunchedEffect(nav) {
        nav.photo.map { it != null }.distinctUntilChanged().collect { rootFocus.requestFocus() }
    }
    val screen by screens.screen.collectAsState()
    val locked by shell.locked.collectAsState()
    val focusVisible by focus.visible.collectAsState()

    CompositionLocalProvider(LocalInputLocked provides locked, LocalFocusVisible provides focusVisible) {
        Box(
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) focus.onKeyDown(event.key)
                    event.type == KeyEventType.KeyDown && screen == WindowScreen.MyPhotos &&
                        routeKey(event, nav, photoView, locked)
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
                // After the gate, so a press it consumed during a lock is seen as consumed here.
                .pointerInput(nav, screen, locked) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val isBackPress = event.type == PointerEventType.Press && event.button == PointerButton.Back
                            if (isBackPress && event.changes.none { it.isConsumed } && screen == WindowScreen.MyPhotos &&
                                act(KeyRouting.route(BackInput.MOUSE_BACK, whereIn(nav), locked), nav, photoView)
                            ) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                // Gives the very first key somewhere to land: with nothing focused, key events never reach the handlers above.
                .focusRequester(rootFocus)
                .focusable(),
        ) {
            when (screen) {
                WindowScreen.Welcome -> {
                    val welcome = remember(parts) {
                        WelcomeState(parts.tracking, parts.welcome, screens::leaveWelcome, scope)
                    }
                    WelcomeScreen(welcome)
                }
                WindowScreen.MyPhotos -> {
                    val browse = remember(parts) { BrowseState(nav.shown, parts.lockState, scope) }
                    val cache = remember(parts) {
                        ThumbCache(parts.previews, SkiaPreviewDecoder(parts.dispatchers.cpu), parts.dispatchers.io)
                    }
                    LaunchedEffect(cache) { cache.followStored() }
                    MyPhotosScreen(shell, browse, nav, cache, photoView, messages)
                }
            }
        }
    }
}

/** Where the user is in My photos, for routing keys. */
private fun whereIn(nav: NavState): Where = when {
    nav.photo.value != null -> Where.PHOTO_VIEW
    nav.atTopLevel -> Where.TOP_LEVEL
    else -> Where.INSIDE_A_GROUP
}

/** Routes a key press in My photos; true when it did something (the key is then used up). */
private fun routeKey(event: KeyEvent, nav: NavState, photoView: PhotoViewState, locked: Boolean): Boolean {
    val where = whereIn(nav)
    val action = when {
        event.key == Key.Escape -> KeyRouting.route(BackInput.ESCAPE, where, locked)
        event.key == Key.DirectionLeft -> KeyRouting.route(PhotoKey.LEFT_ARROW, where, locked)
        event.key == Key.DirectionRight -> KeyRouting.route(PhotoKey.RIGHT_ARROW, where, locked)
        event.key == Key.C && event.isCtrlPressed -> KeyRouting.route(PhotoKey.CTRL_C, where, locked)
        else -> null
    }
    return act(action, nav, photoView)
}

/** Does [action]; true when there was one. */
private fun act(action: RoutedAction?, nav: NavState, photoView: PhotoViewState): Boolean {
    when (action) {
        RoutedAction.Up -> nav.up()
        RoutedAction.Back -> photoView.back()
        RoutedAction.Previous -> photoView.previous()
        RoutedAction.Next -> photoView.next()
        RoutedAction.Copy -> photoView.copy()
        null -> return false
    }
    return true
}
