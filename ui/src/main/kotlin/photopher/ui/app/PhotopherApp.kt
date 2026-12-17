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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.StateFlow
import photopher.core.appearance.Appearance
import photopher.core.concurrency.AppDispatchers
import photopher.core.grouping.Grouping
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
 * screens, feeds the focus-ring rule from key and pointer events, and keeps input out while the app is locked.
 */
@Composable
fun PhotopherApp(parts: UiParts, appearance: Appearance) {
    PhotopherTheme(appearance) { AppContent(parts) }
}

@Composable
private fun AppContent(parts: UiParts) {
    val scope = rememberCoroutineScope()
    val screens = remember(parts) { WindowScreenState(parts.startOnWelcome) }
    val shell = remember(parts) { ShellState(parts.lockState, parts.clock, scope) }
    val focus = remember { FocusVisibility() }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    val screen by screens.screen.collectAsState()
    val locked by shell.locked.collectAsState()
    val focusVisible by focus.visible.collectAsState()

    CompositionLocalProvider(LocalInputLocked provides locked, LocalFocusVisible provides focusVisible) {
        Box(
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) focus.onKeyDown(event.key)
                    false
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
                    val cpu = parts.dispatchers.cpu
                    val browse = remember(parts) {
                        BrowseState(parts.snapshot, parts.lockState, Grouping(Grouping.nameOrderFor(Locale.getDefault())), cpu, scope)
                    }
                    val cache = remember(parts) { ThumbCache(parts.previews, SkiaPreviewDecoder(cpu), parts.dispatchers.io) }
                    MyPhotosScreen(shell, browse, cache)
                }
            }
        }
    }
}
