package photopher.ai.clip

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.nio.FloatBuffer
import java.nio.file.Files
import java.nio.file.Path

/**
 * The CLIP image encoder as one ONNX Runtime session.
 *
 * Nothing from ONNX Runtime is touched until [open], so constructing a [ClipModel] is safe before
 * the native library path is set. [open] is blocking (it reads the model file and builds the
 * session), so call it off the UI thread; it and [close] may be called from any thread.
 *
 * @param imageEncoderFile the int8 image encoder file.
 * @param intraOpThreads how many threads ONNX Runtime may use inside one operator.
 */
class ClipModel(
    private val imageEncoderFile: Path,
    private val intraOpThreads: Int = 2,
) : ClipImageEncoder {
    private var session: OrtSession? = null

    /**
     * Opens the session on the image encoder. Idempotent: once opened, later calls return
     * [ClipOpenResult.Opened] without doing anything. A failure leaves the model closed, and a
     * later call tries again.
     */
    @Synchronized
    override fun open(): ClipOpenResult {
        if (session != null) return ClipOpenResult.Opened
        if (!Files.isRegularFile(imageEncoderFile)) return ClipOpenResult.FileMissing(imageEncoderFile)
        return try {
            val opened = createSession()
            if (hasExpectedShapes(opened)) {
                session = opened
                ClipOpenResult.Opened
            } else {
                opened.close()
                ClipOpenResult.Unusable("unexpected model shape")
            }
        } catch (e: OrtException) {
            ClipOpenResult.Unusable(e.message ?: e::class.java.simpleName)
        } catch (e: LinkageError) {
            // The ONNX Runtime library itself could not be loaded from the natives folder.
            ClipOpenResult.Unusable(e.message ?: e::class.java.simpleName)
        }
    }

    /**
     * One run of the encoder on a preprocessed picture: a tensor of shape [1, 3, 224, 224] in, 512 numbers
     * out. Blocking and synchronised, like [open] and [close]. [ClipRunResult.Failed] when not open or when
     * ONNX Runtime refuses the run; never throws for those.
     */
    @Synchronized
    override fun imageEmbedding(input: FloatArray): ClipRunResult {
        val open = session ?: return ClipRunResult.Failed("not open")
        return try {
            val inputName = open.inputNames.single()
            OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(input), longArrayOf(1, 3, 224, 224)).use { tensor ->
                open.run(mapOf(inputName to tensor)).use { result ->
                    @Suppress("UNCHECKED_CAST")
                    ClipRunResult.Embedded((result[0].value as Array<FloatArray>)[0].copyOf())
                }
            }
        } catch (e: OrtException) {
            ClipRunResult.Failed(e.message ?: e::class.java.simpleName)
        }
    }

    /** Releases the session. Safe to call when never opened, and more than once. */
    @Synchronized
    override fun close() {
        session?.close()
        session = null
    }

    private fun createSession(): OrtSession {
        // The shared environment lives as long as the process; it is deliberately never closed.
        val environment = OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(intraOpThreads)
            options.setInterOpNumThreads(1)
            // Idle intra-op threads sleep instead of spinning: the scan's other stages need the cores.
            options.addConfigEntry("session.intra_op.allow_spinning", "0")
            return environment.createSession(imageEncoderFile.toString(), options)
        }
    }

    /** Exactly one float input of shape [-1, 3, 224, 224] and one float output of shape [-1, 512]. */
    private fun hasExpectedShapes(candidate: OrtSession): Boolean {
        val input = candidate.inputInfo.values.singleOrNull()?.info as? TensorInfo ?: return false
        val output = candidate.outputInfo.values.singleOrNull()?.info as? TensorInfo ?: return false
        return input.type == OnnxJavaType.FLOAT && input.shape.contentEquals(INPUT_SHAPE) &&
            output.type == OnnxJavaType.FLOAT && output.shape.contentEquals(OUTPUT_SHAPE)
    }

    private companion object {
        /** -1 is the free batch size. */
        val INPUT_SHAPE = longArrayOf(-1, 3, 224, 224)
        val OUTPUT_SHAPE = longArrayOf(-1, 512)
    }
}
