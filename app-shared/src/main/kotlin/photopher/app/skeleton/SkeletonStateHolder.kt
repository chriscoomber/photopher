package photopher.app.skeleton

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The skeleton window's state holder. Lives on the UI thread. */
class SkeletonStateHolder(
    private val intake: SampleIntake,
    private val readBack: SampleReadBack,
    private val uiScope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<SkeletonState>(SkeletonState.Working)
    val state: StateFlow<SkeletonState> = mutableState.asStateFlow()
    private var started = false

    /** Takes both samples in at once and shows them read back. Idempotent: a second call does nothing. */
    fun start() {
        if (started) return
        started = true
        uiScope.launch {
            val outcomes = coroutineScope { BundledSample.entries.map { async { outcomeFor(it) } }.awaitAll() }
            mutableState.value = SkeletonState.Done(outcomes)
        }
    }

    /** One sample's failure never stops the other: it becomes that sample's [SampleOutcome.NotShown]. */
    private suspend fun outcomeFor(sample: BundledSample): SampleOutcome =
        try {
            when (val result = intake.takeIn(sample)) {
                is IntakeResult.Failed -> SampleOutcome.NotShown(sample, result.problem)
                is IntakeResult.Stored -> readBack.readBack(sample, result.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SampleOutcome.NotShown(sample, SampleProblem.Unexpected(e.message ?: e::class.simpleName ?: "unknown"))
        }
}
