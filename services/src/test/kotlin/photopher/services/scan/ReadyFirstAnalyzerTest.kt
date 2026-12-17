package photopher.services.scan

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.ports.AnalysisResult
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.PhotoAnalyzer
import photopher.core.ports.RgbaPicture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ReadyFirstAnalyzerTest {
    private val picture = RgbaPicture(1, 1, ByteArray(4))

    /** Counts its calls; [prepareGate], when set, holds prepare until completed. */
    private class Counting(var readiness: AnalyzerReadiness = AnalyzerReadiness.Ready) : PhotoAnalyzer {
        var prepares = 0
        var analyses = 0
        var preparedWhenAnalysed = mutableListOf<Boolean>()
        var prepareGate: CompletableDeferred<Unit>? = null
        private var prepared = false
        var closed = false

        override suspend fun prepare(): AnalyzerReadiness {
            prepares++
            prepareGate?.await()
            prepared = true
            return readiness
        }

        override suspend fun analyze(picture: RgbaPicture): AnalysisResult {
            analyses++
            preparedWhenAnalysed += prepared
            return AnalysisResult.Done
        }

        override fun close() {
            closed = true
        }
    }

    @Test
    fun `an analysis asked for before preparing prepares first`() = runTest {
        val inner = Counting()
        assertEquals(AnalysisResult.Done, ReadyFirstAnalyzer(inner).analyze(picture))
        assertEquals(listOf(true), inner.preparedWhenAnalysed)
    }

    @Test
    fun `an analysis asked for while preparing waits for it`() = runTest {
        val inner = Counting().also { it.prepareGate = CompletableDeferred() }
        val analyzer = ReadyFirstAnalyzer(inner)
        val preparing = async { analyzer.prepare() }
        val analysing = async { analyzer.analyze(picture) }
        runCurrent()
        assertFalse(analysing.isCompleted)
        inner.prepareGate!!.complete(Unit)
        runCurrent()
        assertTrue(analysing.isCompleted)
        assertEquals(AnalyzerReadiness.Ready, preparing.await())
        assertEquals(listOf(true), inner.preparedWhenAnalysed)
    }

    @Test
    fun `prepares only once however often it is asked`() = runTest {
        val inner = Counting()
        val analyzer = ReadyFirstAnalyzer(inner)
        analyzer.prepare()
        analyzer.analyze(picture)
        analyzer.analyze(picture)
        assertEquals(AnalyzerReadiness.Ready, analyzer.prepare())
        assertEquals(1, inner.prepares)
    }

    @Test
    fun `an analyzer that can't work fails each analysis without running it`() = runTest {
        val inner = Counting(AnalyzerReadiness.Unavailable("no model"))
        val result = ReadyFirstAnalyzer(inner).analyze(picture)
        assertIs<AnalysisResult.Failed>(result)
        assertEquals(0, inner.analyses)
    }

    @Test
    fun `a preparation that was cancelled is tried again by the next call`() = runTest {
        val inner = Counting().also { it.prepareGate = CompletableDeferred() }
        val analyzer = ReadyFirstAnalyzer(inner)
        val first = async { analyzer.prepare() }
        runCurrent()
        first.cancel()
        runCurrent()
        inner.prepareGate = null
        assertEquals(AnalyzerReadiness.Ready, analyzer.prepare())
        assertEquals(2, inner.prepares)
    }

    @Test
    fun `closing closes the analyzer inside`() = runTest {
        val inner = Counting()
        ReadyFirstAnalyzer(inner).close()
        assertTrue(inner.closed)
    }
}
