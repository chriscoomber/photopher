package photopher.build

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PinnedModelRuleTest {
    @TempDir
    lateinit var folder: File

    // SHA-256 of the three bytes "abc".
    private val abcSha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test
    fun `passes a model whose checksum matches the pin`() {
        val model = folder.resolve("m.onnx").apply { writeText("abc") }
        assertNull(PinnedModelRule.problem(model, abcSha.uppercase()))
    }

    @Test
    fun `fails a model that is missing`() {
        val problem = assertNotNull(PinnedModelRule.problem(folder.resolve("none.onnx"), abcSha))
        assertTrue(problem.startsWith(PinnedModelRule.ADVICE))
    }

    @Test
    fun `fails a model whose checksum differs from the pin`() {
        val model = folder.resolve("m.onnx").apply { writeText("abd") }
        assertEquals(PinnedModelRule.ADVICE, PinnedModelRule.problem(model, abcSha))
    }

    @Test
    fun `fails a model with no pin`() {
        val model = folder.resolve("m.onnx").apply { writeText("abc") }
        assertEquals(PinnedModelRule.ADVICE, PinnedModelRule.problem(model, null))
    }
}
