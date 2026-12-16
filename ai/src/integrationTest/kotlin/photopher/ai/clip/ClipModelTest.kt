package photopher.ai.clip

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.RgbaPicture
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Real ONNX Runtime (from `onnxruntime.native.path`) on the real model (from `photopher.modelFile`). */
class ClipModelTest {
    @TempDir
    lateinit var folder: Path

    private val modelFile: Path = Path.of(requireNotNull(System.getProperty("photopher.modelFile")) { "photopher.modelFile is not set" })

    @Test
    fun `opens a session on the bundled image encoder`() {
        ClipModel(modelFile).use { model ->
            assertEquals(ClipOpenResult.Opened, model.open())
            assertEquals(ClipOpenResult.Opened, model.open())
        }
    }

    @Test
    fun `reports a missing model file`() {
        val missing = folder.resolve("missing.onnx")
        ClipModel(missing).use { assertEquals(ClipOpenResult.FileMissing(missing), it.open()) }
    }

    @Test
    fun `reports a file that is not a model as unusable`() {
        val notAModel = Files.write(folder.resolve("not-a-model.onnx"), "this is not an ONNX file".toByteArray())
        ClipModel(notAModel).use { assertIs<ClipOpenResult.Unusable>(it.open()) }
    }

    @Test
    fun `the embedder reports ready once the model is open`() {
        ClipImageEmbedder(ClipModel(modelFile), Dispatchers.Default).use { embedder ->
            assertEquals(AnalyzerReadiness.Ready, runBlocking { embedder.prepare() })
        }
    }

    private val picture = RgbaPicture(300, 240, ByteArray(300 * 240 * 4) { (it * 13).toByte() })

    @Test
    fun `the image encoder gives 512 numbers for a picture`() {
        ClipModel(modelFile).use { model ->
            model.open()
            val result = assertIs<ClipRunResult.Embedded>(model.imageEmbedding(ClipPreprocessing.toInput(picture)))
            assertEquals(512, result.vector.size)
        }
    }

    @Test
    fun `the same picture gives the same numbers`() {
        ClipModel(modelFile).use { model ->
            model.open()
            val input = ClipPreprocessing.toInput(picture)
            assertEquals(model.imageEmbedding(input), model.imageEmbedding(input))
        }
    }

    @Test
    fun `running before opening fails without throwing`() {
        ClipModel(modelFile).use { assertEquals(ClipRunResult.Failed("not open"), it.imageEmbedding(FloatArray(3 * 224 * 224))) }
    }
}
