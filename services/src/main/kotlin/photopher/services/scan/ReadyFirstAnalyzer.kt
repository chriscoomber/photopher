package photopher.services.scan

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import photopher.core.ports.AnalysisResult
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.PhotoAnalyzer
import photopher.core.ports.RgbaPicture

/**
 * Makes sure [inner] is prepared, once, before it analyses anything. The startup check can reach the analyzers
 * while the launcher's preparation is still loading the model; without this, those photos would be analysed by
 * an analyzer with nothing loaded.
 *
 * [prepare] runs the inner preparation the first time and gives the same answer afterwards; callers that come
 * while it runs wait for it. A preparation that was cancelled is run again by the next caller. [analyze] prepares
 * first; an analyzer that can't work fails each analysis without running it. Safe to call from any coroutine.
 */
class ReadyFirstAnalyzer(private val inner: PhotoAnalyzer) : PhotoAnalyzer {
    private val preparing = Mutex()
    private var readiness: AnalyzerReadiness? = null

    override suspend fun prepare(): AnalyzerReadiness = preparing.withLock {
        readiness ?: inner.prepare().also { readiness = it }
    }

    override suspend fun analyze(picture: RgbaPicture): AnalysisResult = when (val ready = prepare()) {
        AnalyzerReadiness.Ready -> inner.analyze(picture)
        is AnalyzerReadiness.Unavailable -> AnalysisResult.Failed("not available: ${ready.reason}")
    }

    override fun close() = inner.close()
}
