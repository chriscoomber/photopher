package photopher.app.ai

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.app.EditionContext
import photopher.app.NativeLibraryPaths
import photopher.app.ProductionDispatchers
import photopher.core.ports.AnalyzerReadiness
import photopher.data.AppDirs
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.io.path.name
import kotlin.io.path.relativeTo
import kotlin.time.Duration.Companion.seconds

/** The AI edition's own end-to-end check, run beside the skeleton tests both editions share. */
class AiEditionEndToEndTest {
    @TempDir
    lateinit var appData: Path

    @Test
    fun `the AI edition prepares the image encoder at start`() {
        assertEquals(AnalyzerReadiness.Ready, prepareImageEncoder())
    }

    /**
     * ONNX Runtime's loader makes one empty `onnxruntime-java<digits>` folder in the temporary folder
     * and removes it only when the JVM exits; with every library already in the natives folder it
     * writes nothing into it. That empty folder is accepted; any file, or any other folder, is not.
     */
    @Test
    fun `preparing the image encoder leaves nothing in the temporary folder but an empty ONNX Runtime folder`() {
        val tmp = Path.of(System.getProperty("java.io.tmpdir"))
        assertEquals(AnalyzerReadiness.Ready, prepareImageEncoder())

        val unexpected = mutableListOf<String>()
        val onnxFolders = mutableListOf<Path>()
        Files.newDirectoryStream(tmp).use { entries ->
            for (entry in entries) {
                // The test's own app data folder holds its two stores, not unpacked code.
                if (entry == appData || entry.startsWith(appData)) continue
                if (Files.isDirectory(entry) && ONNX_FOLDER.matches(entry.name)) {
                    onnxFolders.add(entry)
                    Files.walk(entry).use { below -> below.filter { it != entry }.forEach { unexpected += it.relativeTo(tmp).toString() } }
                } else if (Files.isDirectory(entry)) {
                    unexpected += entry.relativeTo(tmp).toString()
                    Files.walk(entry).use { below -> below.filter { it != entry }.forEach { unexpected += it.relativeTo(tmp).toString() } }
                } else {
                    unexpected += entry.relativeTo(tmp).toString()
                }
            }
        }
        assertTrue(onnxFolders.size <= 1, "more than one ONNX Runtime folder: ${onnxFolders.map { it.relativeTo(tmp) }}")
        assertEquals(emptyList(), unexpected.sorted(), "unexpected paths in the temporary folder ($tmp)")
    }

    /** The shared set-up: natives configured, the edition's features built, the encoder prepared, the analyzer closed. */
    private fun prepareImageEncoder(): AnalyzerReadiness {
        val dirs = assertNotNull(AppDirs.of(appData, System::getProperty))
        NativeLibraryPaths.configure(dirs.nativeDir)

        val features = aiEditionFeatures(EditionContext(dirs, ProductionDispatchers.create()))

        return features.analyzers.single().use { analyzer ->
            runBlocking { withTimeout(60.seconds) { analyzer.prepare() } }
        }
    }

    private companion object {
        val ONNX_FOLDER = Regex("onnxruntime-java\\d+")
    }
}
