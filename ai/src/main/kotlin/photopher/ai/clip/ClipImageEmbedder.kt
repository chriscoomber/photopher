package photopher.ai.clip

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import photopher.core.ports.AnalysisResult
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.PhotoAnalyzer
import photopher.core.ports.RgbaPicture

/**
 * The AI edition's photo analyzer, built on the CLIP image encoder. [analyze] runs the encoder on the
 * decoded picture and drops the vector: nothing is kept until a store for embeddings exists.
 *
 * @param model the encoder to open and run.
 * @param aiContext the context the session is created on, so [prepare] never blocks its caller.
 */
class ClipImageEmbedder(
    private val model: ClipImageEncoder,
    private val aiContext: CoroutineDispatcher,
) : PhotoAnalyzer {
    /** Opens the model on [aiContext]. Expected failures come back as [AnalyzerReadiness.Unavailable], never thrown. */
    override suspend fun prepare(): AnalyzerReadiness = withContext(aiContext) {
        when (val result = model.open()) {
            ClipOpenResult.Opened -> AnalyzerReadiness.Ready
            is ClipOpenResult.FileMissing -> AnalyzerReadiness.Unavailable("model file not found: ${result.file}")
            is ClipOpenResult.Unusable -> AnalyzerReadiness.Unavailable(result.reason)
        }
    }

    /** Preprocesses [picture] and runs the encoder on [aiContext]. A failed run is a failed analysis, never an exception. */
    override suspend fun analyze(picture: RgbaPicture): AnalysisResult = withContext(aiContext) {
        when (val run = model.imageEmbedding(ClipPreprocessing.toInput(picture))) {
            is ClipRunResult.Embedded -> AnalysisResult.Done
            is ClipRunResult.Failed -> AnalysisResult.Failed(run.reason)
        }
    }

    /** Releases the model. */
    override fun close() = model.close()
}
