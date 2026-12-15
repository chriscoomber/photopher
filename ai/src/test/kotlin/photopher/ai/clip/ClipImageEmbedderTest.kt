package photopher.ai.clip

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import photopher.core.ports.AnalyzerReadiness
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** These tests need no ONNX Runtime: a missing model file is reported before it is touched. */
class ClipImageEmbedderTest {
    @TempDir
    lateinit var folder: Path

    @Test
    fun `reports the analyzer unavailable and names the file when the model is missing`() = runTest {
        val file = folder.resolve(ClipModelFiles.IMAGE_ENCODER)
        val embedder = ClipImageEmbedder(ClipModel(file), StandardTestDispatcher(testScheduler))

        val readiness = assertIs<AnalyzerReadiness.Unavailable>(embedder.prepare())

        assertTrue(file.toString() in readiness.reason, readiness.reason)
    }

    @Test
    fun `reports a missing model file from the model itself`() {
        val file = folder.resolve("none.onnx")
        assertEquals(ClipOpenResult.FileMissing(file), ClipModel(file).open())
    }

    @Test
    fun `closing a model that was never opened does nothing, even twice`() {
        val model = ClipModel(folder.resolve("none.onnx"))
        model.close()
        model.close()
    }
}
