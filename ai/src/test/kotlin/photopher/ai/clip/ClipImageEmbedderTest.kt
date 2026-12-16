package photopher.ai.clip

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import kotlinx.coroutines.asCoroutineDispatcher
import photopher.core.ports.AnalysisResult
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.RgbaPicture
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

    /** A fake encoder: remembers its input and answers as told. */
    private class FakeEncoder(var answer: ClipRunResult = ClipRunResult.Embedded(FloatArray(512))) : ClipImageEncoder {
        var input: FloatArray? = null
        var thread: String? = null
        override fun open(): ClipOpenResult = ClipOpenResult.Opened
        override fun imageEmbedding(input: FloatArray): ClipRunResult {
            this.input = input
            thread = Thread.currentThread().name
            return answer
        }
        override fun close() {}
    }

    private val picture = RgbaPicture(2, 2, ByteArray(16) { 100 })

    @Test
    fun `analysing passes the preprocessed picture to the encoder and reports done`() = runTest {
        val encoder = FakeEncoder()
        val result = ClipImageEmbedder(encoder, StandardTestDispatcher(testScheduler)).analyze(picture)
        assertEquals(AnalysisResult.Done, result)
        assertTrue(ClipPreprocessing.toInput(picture).contentEquals(encoder.input))
    }

    @Test
    fun `analysing before the model is open fails without throwing`() = runTest {
        val embedder = ClipImageEmbedder(ClipModel(folder.resolve("none.onnx")), StandardTestDispatcher(testScheduler))
        assertEquals(AnalysisResult.Failed("not open"), embedder.analyze(picture))
    }

    @Test
    fun `an encoder failure becomes a failed analysis`() = runTest {
        val encoder = FakeEncoder(ClipRunResult.Failed("session broke"))
        assertEquals(AnalysisResult.Failed("session broke"), ClipImageEmbedder(encoder, StandardTestDispatcher(testScheduler)).analyze(picture))
    }

    @Test
    fun `analysis runs on the AI context`() {
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "ai-thread") }
        try {
            val encoder = FakeEncoder()
            kotlinx.coroutines.runBlocking { ClipImageEmbedder(encoder, executor.asCoroutineDispatcher()).analyze(picture) }
            assertTrue(encoder.thread!!.startsWith("ai-thread"))
        } finally {
            executor.shutdown()
        }
    }
}
