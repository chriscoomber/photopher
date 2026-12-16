package photopher.services.scan

import photopher.core.ports.LockProgress

/**
 * Makes progress safe to show: the total never goes down, the done count never goes down and never passes
 * the total, whatever order the snapshots arrive in.
 *
 * The pipeline's counter builds each snapshot inside its lock but reports it outside, so two snapshots can
 * reach the sink swapped. The merge happens under one lock, and the merged value is forwarded inside that
 * same lock and only when it changed, so what [target] sees is in order too. [target] must not block: the
 * lock state it feeds is a `StateFlow` value set.
 */
internal class MonotonicProgress(private val target: LockProgress) : LockProgress {
    private val lock = Any()
    private var done = 0
    private var aboutTotal = 0
    private var forwardedAny = false

    override fun update(done: Int, aboutTotal: Int) {
        synchronized(lock) {
            val newTotal = maxOf(this.aboutTotal, aboutTotal)
            val newDone = minOf(maxOf(this.done, done), newTotal)
            if (forwardedAny && newDone == this.done && newTotal == this.aboutTotal) return
            this.done = newDone
            this.aboutTotal = newTotal
            forwardedAny = true
            target.update(newDone, newTotal)
        }
    }
}
