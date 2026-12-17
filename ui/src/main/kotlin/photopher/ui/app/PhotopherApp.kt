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
import photopher.core.ports.ThumbnailStore
import photopher.core.work.LockState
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
import photopher.ui.nav.RoutedAction
import photopher.ui.shell.MyPhotosScreen
import photopher.ui.shell.ShellState
import photopher.ui.shell.inputGate
import photopher.ui.theme.PhotopherTheme
import photopher.ui.welcome.WelcomeScreen
import photopher.ui.welcome.WelcomeState
import java.util.Locale

/** Everything the window content needs, built by the composition root. */
data class UiParts(
    val tracking: FolderTracking,
    val welcome: WelcomeActions,
    val lockState: StateFlow<LockState>,
    val snapshot: StateFlow<LibrarySnapshot>,
    val previews: ThumbnailStore,
    val dispatchers: AppDispatchers,
    val clock: Clock,
    val startOnWelcome: Boolean,
)

/**
 * The window content: Welcome or My photos, in the theme for [appearance]. It makes the state holders of the
 * screens, feeds the focus-ring rule from key and pointer events, keeps input out while the app is locked, and
 * sends Escape and the mouse's back button to where the user is in My photos.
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
    val nav = remember(parts) {
        NavState(parts.snapshot, Grouping(NameOrder.forLocale(Locale.getDefault())), parts.dispatchers.cpu, scope)
    }
    val focus = remember { FocusVisibility() }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    // Going to another level removes the tile or button that had focus, which would leave nothing focused, and
    // then no key (Escape included) would reach the window's handlers: focus goes back to the root instead.
    LaunchedEffect(nav) {
        nav.shown.map { it?.level?.key }.distinctUntilChanged().collect { rootFocus.requestFocus() }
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
                    event.type == KeyEventType.KeyDown && event.key == Key.Escape && screen == WindowScreen.MyPhotos &&
                        goBack(BackInput.ESCAPE, nav, locked)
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
                                goBack(BackInput.MOUSE_BACK, nav, locked)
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
                    MyPhotosScreen(shell, browse, nav, cache)
                }
            }
        }
    }
}

/** Acts on Escape or the mouse's back button in My photos; true when it did something (the input is then used up). */
private fun goBack(input: BackInput, nav: NavState, locked: Boolean): Boolean =
    when (KeyRouting.route(input, nav.atTopLevel, locked)) {
        RoutedAction.Up -> {
            nav.up()
            true
        }
        null -> false
    }
