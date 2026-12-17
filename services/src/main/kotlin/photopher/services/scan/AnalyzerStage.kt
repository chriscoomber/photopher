package photopher.services.scan

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import photopher.core.ports.AnalysisResult
import photopher.core.ports.PhotoAnalyzer

/**
 * Runs each analyzer, in list order, on the picture the processors decoded. A failing analyzer is
 * counted and the file goes on: the row and preview are still written.
 */
internal class AnalyzerStage(private val analyzers: List<PhotoAnalyzer>) {
    /** The stage's one worker: runs until [input] is closed. */
    suspend fun run(input: ReceiveChannel<FileOutcome>, output: SendChannel<FileOutcome>) {
        for (outcome in input) output.send(if (outcome is FileOutcome.Processed) analyse(outcome) else outcome)
    }

    private suspend fun analyse(outcome: FileOutcome.Processed): FileOutcome.Processed {
        val picture = checkNotNull(outcome.picture) { "the processors keep the picture when analyzers exist" }
        var failures = 0
        for (analyzer in analyzers) {
            val result = try {
                analyzer.analyze(picture)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AnalysisResult.Failed(e.message ?: e::class.java.simpleName)
            }
            if (result is AnalysisResult.Failed) failures++
        }
        // The picture is released here: the copy sent on carries none.
        return FileOutcome.Processed(
            outcome.file, outcome.record, outcome.jpeg, outcome.route, picture = null, analyzerFailures = failures, replacing = outcome.replacing,
        )
    }
}
