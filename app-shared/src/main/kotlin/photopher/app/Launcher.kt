package photopher.app

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import photopher.app.skeleton.SkeletonScreen
import photopher.app.skeleton.SkeletonState
import photopher.core.place.PathKeyPolicy
import photopher.core.place.UnchangedPathKeys
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AnalyzerReadiness
import photopher.platform.OsFamily
import photopher.platform.PortableAppDataLocation
import photopher.platform.WindowsAppDataLocation
import photopher.ui.strings.Res
import photopher.ui.strings.app_name
import kotlin.time.Duration.Companion.seconds

/**
 * The entry both editions' `main` call. Blocks until the window closes.
 *
 * Start-up runs on the calling thread, never the UI thread: locate the folders, point the native
 * libraries at the app's own copies (before anything loads one), open the stores, load libheif,
 * start the skeleton, start each analyzer's preparation, show the window. Afterwards it waits up to
 * five seconds for running work, closes the analyzers, then the stores.
 *
 * @param buildFeatures builds the edition's parts; it runs after the library paths are set, so it
 *   may construct classes that load native code later
 */
fun launchPhotopher(buildFeatures: (EditionContext) -> EditionFeatures) {
    val os = OsFamily.of(System.getProperty("os.name"))
    val location = if (os == OsFamily.WINDOWS) WindowsAppDataLocation(System::getenv)
    else PortableAppDataLocation(os, System::getenv, System.getProperty("user.home"))

    val located = AppBootstrap.locate(location, System::getProperty)
    if (located is BootstrapResult.Located) NativeLibraryPaths.configure(located.dirs.nativeDir)

    val dispatchers = ProductionDispatchers.create()
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val uiScope = appScope + Dispatchers.Main

    var features = EditionFeatures(emptyList())
    var root: AppRoot? = null
    val state: StateFlow<SkeletonState>
    when (located) {
        is BootstrapResult.Failed -> state = MutableStateFlow(SkeletonState.StartFailed(located.problem))
        is BootstrapResult.Located -> {
            features = buildFeatures(EditionContext(located.dirs, dispatchers))
            val pathKeys: PathKeyPolicy = if (os == OsFamily.WINDOWS) UpperCaseUtf16PathKeys else UnchangedPathKeys
            val appRoot = AppRoot(located.dirs, dispatchers, pathKeys, ProductionOpeners(pathKeys, dispatchers))
            root = appRoot
            when (val opened = appRoot.open(uiScope)) {
                is RootOpenResult.Opened -> {
                    state = opened.skeleton.state
                    opened.skeleton.start()
                }
                is RootOpenResult.Failed -> state = MutableStateFlow(SkeletonState.StartFailed(opened.problem))
            }
        }
    }

    // Until a logging component exists, a model that did not load is reported on stderr only.
    features.analyzers.forEach { analyzer ->
        appScope.launch {
            val readiness = analyzer.prepare()
            if (readiness is AnalyzerReadiness.Unavailable) System.err.println("AI model not loaded: ${readiness.reason}")
        }
    }

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = stringResource(Res.string.app_name),
            state = rememberWindowState(width = 760.dp, height = 520.dp),
        ) {
            SkeletonScreen(state.collectAsState().value)
        }
    }

    // Running work gets five seconds to stop; stores are closed only after it, never under a write.
    runBlocking { withTimeoutOrNull(5.seconds) { appScope.coroutineContext.job.cancelAndJoin() } }
    features.analyzers.forEach { it.close() }
    root?.close()
}
