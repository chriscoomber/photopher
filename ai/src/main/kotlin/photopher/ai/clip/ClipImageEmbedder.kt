package photopher.ai.clip

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.PhotoAnalyzer

/**
 * The AI edition's photo analyzer, built on the CLIP image encoder. So far it only prepares: the
 * analysis call arrives with the first scan that uses it.
 *
 * @param model the encoder to open.
 * @param aiContext the context the session is created on, so [prepare] never blocks its caller.
 */
class ClipImageEmbedder(
    private val model: ClipModel,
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

    /** Releases the model. */
    override fun close() = model.close()
}
