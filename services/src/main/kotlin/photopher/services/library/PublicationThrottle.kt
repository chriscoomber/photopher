package photopher.services.library

/** What to do about publishing the library after something happened. */
internal sealed interface PublishDecision {
    /** Publish now; a scheduled publication, if any, is cancelled. */
    data object PublishNow : PublishDecision

    /** Publish at [atMillis]. */
    data class ScheduleAt(val atMillis: Long) : PublishDecision

    /** Do nothing: a publication is already waiting and the change joins it. */
    data object NoAction : PublishDecision
}

/**
 * The rule that keeps the library from being republished more than once per interval while a lock is on.
 * Pure: the caller supplies the times and keeps the state (when it last published, whether one is waiting).
 */
internal class PublicationThrottle(private val intervalMillis: Long = 300) {
    /** What to do after a change set changed the model. */
    fun onChange(nowMillis: Long, lastPublishedAtMillis: Long, locked: Boolean, scheduled: Boolean): PublishDecision = when {
        !locked -> PublishDecision.PublishNow
        nowMillis - lastPublishedAtMillis >= intervalMillis -> PublishDecision.PublishNow
        scheduled -> PublishDecision.NoAction
        else -> PublishDecision.ScheduleAt(lastPublishedAtMillis + intervalMillis)
    }

    /** What to do when the lock goes from Locked to Idle. */
    fun onLockEnded(changedSincePublication: Boolean): PublishDecision =
        if (changedSincePublication) PublishDecision.PublishNow else PublishDecision.NoAction
}
