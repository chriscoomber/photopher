package photopher.app

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.window.Window
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.stringResource
import photopher.app.start.StartProblem
import photopher.app.start.StartProblemScreen
import photopher.core.appearance.Appearance
import photopher.core.place.PathKeyPolicy
import photopher.core.place.UnchangedPathKeys
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AnalyzerReadiness
import photopher.core.work.LockState
import photopher.services.scan.ReadyFirstAnalyzer
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.PortableAppDataLocation
import photopher.platform.WindowsAppDataLocation
import photopher.platform.clipboard.AwtClipboard
import photopher.platform.files.PlatformFiles
import photopher.platform.instance.RunningInstance
import photopher.platform.instance.SingleInstance
import photopher.platform.instance.WindowRestore
import photopher.ui.app.PhotopherApp
import photopher.ui.app.UiParts
import photopher.ui.shell.InputGate
import photopher.ui.strings.Res
import photopher.ui.strings.app_name
import photopher.ui.theme.PhotopherTheme
import java.awt.Dimension
import java.util.concurrent.atomic.AtomicReference
import java.awt.GraphicsEnvironment
import kotlin.system.exitProcess

/** What start-up made: the window's content, or why there is none. */
private sealed interface Started {
    data class Ready(val parts: UiParts) : Started
    data class Failed(val problem: StartProblem) : Started
}

/**
 * The entry both editions' `main` call. Runs until the window closes, then ends the process; it returns only when
 * another Photopher is running already.
 *
 * Start-up runs on the calling thread, never the UI thread: locate the folders, take the single-instance lock
 * (when another Photopher holds it, ask that one to come to the front and return at once, having opened nothing),
 * point the native libraries at the app's own copies (before anything loads one), open and wire everything (see
 * [AppRoot]), start each analyzer's preparation, show the window. While the window is open, each later launch
 * brings it to the front. Afterwards it waits up to five seconds for the user's saves and running work, closes the analyzers, then the
 * stores (see [Shutdown]), and lets the lock go.
 *
 * @param buildFeatures builds the edition's parts; it runs after the library paths are set, so it
 *   may construct classes that load native code later
 */
fun launchPhotopher(buildFeatures: (EditionContext) -> EditionFeatures) {
    val os = OsFamily.of(System.getProperty("os.name"))
    val userHome = System.getProperty("user.home")
    val location = if (os == OsFamily.WINDOWS) WindowsAppDataLocation(System::getenv)
    else PortableAppDataLocation(os, System::getenv, userHome)

    val located = AppBootstrap.locate(location, System::getProperty)
    val appData = (located as? BootstrapResult.Located)?.dirs?.appData
    // When another Photopher is running, it is asked forward and nothing below runs: no store, context or window.
    val ran = LaunchGate.passOrExit(appData, SingleInstance(PlatformPorts.foregroundHandover(os)), System.err::println) { running ->
        runPhotopher(os, userHome, located, running, buildFeatures)
    }
    // Everything is closed and the lock is free. Ending here means no thread left over can keep a windowless Photopher alive.
    if (ran) exitProcess(0)
}

/** Everything after the instance lock: see [launchPhotopher]. [running] is the held lock, or null without the guard. */
private fun runPhotopher(
    os: OsFamily,
    userHome: String,
    located: BootstrapResult,
    running: RunningInstance?,
    buildFeatures: (EditionContext) -> EditionFeatures,
) {
    if (located is BootstrapResult.Located) NativeLibraryPaths.configure(located.dirs.nativeDir)

    val dispatchers = ProductionDispatchers.create()
    // Long-lived coordination (the work queue, the library) must never queue behind file reads or use Default.
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val saves = UserSaves()

    // The main window, for the folder picker to be modal to; set once the window exists.
    val mainWindow = AtomicReference<java.awt.Window?>(null)
    var features = EditionFeatures(emptyList())
    var root: AppRoot? = null
    val started: Started = when (located) {
        is BootstrapResult.Failed -> Started.Failed(located.problem)
        is BootstrapResult.Located -> {
            // Each analyzer prepares before its first analysis: the startup check can reach it while it is loading.
            features = EditionFeatures(buildFeatures(EditionContext(located.dirs, dispatchers)).analyzers.map(::ReadyFirstAnalyzer))
            val pathKeys: PathKeyPolicy = if (os == OsFamily.WINDOWS) UpperCaseUtf16PathKeys else UnchangedPathKeys
            val platform = PlatformParts(
                // The picker is owned by the window, which exists only once the application starts below.
                picker = PlatformPorts.folderPicker { mainWindow.get() },
                files = { allowed -> PlatformFiles.forOs(os, dispatchers.io, allowed) },
                drives = PlatformPorts.drives(os, dispatchers.io),
                knownFolders = PlatformPorts.knownFolders(os, dispatchers.io, System::getenv, userHome),
                clipboard = AwtClipboard(dispatchers.io),
                viewTarget = WindowSizing.pictureTarget(screenSizes()),
            )
            val appRoot = AppRoot(
                located.dirs, dispatchers, pathKeys, ProductionOpeners(pathKeys, dispatchers), platform,
                features, ProductionDispatchers.workerCounts(), saves = saves,
            )
            root = appRoot
            when (val opened = runBlocking { appRoot.open(appScope) }) {
                is RootOpenResult.Opened -> Started.Ready(opened.parts)
                is RootOpenResult.Failed -> Started.Failed(opened.problem)
            }
        }
    }
    // The window says why in plain words; the detail (paths, exception text) is for whoever looks at the error output.
    if (started is Started.Failed) System.err.println("Photopher could not start: ${started.problem}")

    // Until a logging component exists, a model that did not load is reported on stderr only.
    features.analyzers.forEach { analyzer ->
        appScope.launch {
            val readiness = analyzer.prepare()
            if (readiness is AnalyzerReadiness.Unavailable) System.err.println("AI model not loaded: ${readiness.reason}")
        }
    }

    val usable = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    // By default Compose ends the process as soon as the window closes, and nothing after this would run.
    application(exitProcessOnExit = false) {
        val windowState = rememberWindowState(
            position = WindowPosition.Aligned(Alignment.Center),
            size = WindowSizing.opening(DpSize(usable.width.dp, usable.height.dp)),
        )
        Window(
            onCloseRequest = ::exitApplication,
            title = stringResource(Res.string.app_name),
            state = windowState,
            // During a lock every key is stopped except Alt+F4, so the window can always be closed.
            onPreviewKeyEvent = { event ->
                val lock = (started as? Started.Ready)?.parts?.lockState?.value ?: LockState.Idle
                InputGate.blocksKey(lock, event.isAltPressed, event.key)
            },
        ) {
            // Each later launch asks this window forward: shown again if minimised (still maximised if it was),
            // then to the front and focused. Nothing else changes, so a lock, a photo or a dialog stay as they were.
            // It never looks at the lock: the input gate stops only the user's input, not this window's own calls.
            if (running != null) {
                LaunchedEffect(window) {
                    running.activationRequests(dispatchers.io).collect {
                        window.extendedState = WindowRestore.shownAgain(window.extendedState)
                        window.toFront()
                        window.requestFocus()
                    }
                }
            }
            SideEffect { mainWindow.set(window) }
            // The frame's size is known only once the window is showing, so the minimum is set then.
            LaunchedEffect(window) {
                while (!window.isShowing) delay(WINDOW_SHOWING_POLL_MILLIS)
                val insets = window.insets
                window.minimumSize = WindowSizing.minimum(insets.left + insets.right, insets.top + insets.bottom, Dimension(usable.width, usable.height))
            }
            PhotopherTheme(Appearance.DEFAULT) {
                when (started) {
                    is Started.Ready -> PhotopherApp(started.parts, Appearance.DEFAULT)
                    is Started.Failed -> StartProblemScreen(started.problem)
                }
            }
        }
    }

    runBlocking { Shutdown.stop(saves, appScope, features.analyzers + listOfNotNull(root), System.err::println) }
}

private const val WINDOW_SHOWING_POLL_MILLIS = 20L

/** Every screen's logical size and display scale; none when there is no display. */
private fun screenSizes(): List<ScreenSize> {
    val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
    if (GraphicsEnvironment.isHeadless()) return emptyList()
    return environment.screenDevices.map { device ->
        val configuration = device.defaultConfiguration
        ScreenSize(configuration.bounds.width, configuration.bounds.height, configuration.defaultTransform.scaleX)
    }
}
