package photopher.app.ai

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.app.EditionContext
import photopher.app.NativeLibraryPaths
import photopher.app.ProductionDispatchers
import photopher.core.ports.AnalyzerReadiness
import photopher.data.AppDirs
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.seconds

/** The AI edition's own end-to-end check, run beside the skeleton tests both editions share. */
class AiEditionEndToEndTest {
    @TempDir
    lateinit var appData: Path

    @Test
    fun `the AI edition prepares the image encoder at start`() {
        val dirs = assertNotNull(AppDirs.of(appData, System::getProperty))
        NativeLibraryPaths.configure(dirs.nativeDir)

        val features = aiEditionFeatures(EditionContext(dirs, ProductionDispatchers.create()))

        features.analyzers.single().use { analyzer ->
            assertEquals(AnalyzerReadiness.Ready, runBlocking { withTimeout(60.seconds) { analyzer.prepare() } })
        }
    }
}
