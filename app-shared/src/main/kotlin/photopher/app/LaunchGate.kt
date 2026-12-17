package photopher.app

import photopher.platform.instance.InstanceStart
import photopher.platform.instance.RunningInstance
import photopher.platform.instance.SingleInstance
import java.nio.file.Path

/** The first step of start-up: one Photopher at a time. */
internal object LaunchGate {
    /**
     * Runs [rest] (the rest of start-up, where every store, dispatcher and window is made) unless another
     * Photopher holds the lock in [appData]: that one is asked to come forward and [rest] never runs. Returns
     * whether [rest] ran.
     *
     * [rest] gets the held lock, which is let go once it returns. It gets null, and runs without the guard, when
     * no app data folder was found ([appData] null; it then shows why) or the lock can't be taken for another
     * reason, which is said on [report]: better a second Photopher than none for a problem she can't fix.
     */
    fun passOrExit(appData: Path?, instance: SingleInstance, report: (String) -> Unit, rest: (RunningInstance?) -> Unit): Boolean {
        val running = when (val start = appData?.let(instance::acquireOrSignal)) {
            null -> null
            is InstanceStart.First -> start.instance
            InstanceStart.AlreadyRunning -> return false
            is InstanceStart.Unavailable -> {
                report("Photopher starts without the one-at-a-time guard: ${start.reason}")
                null
            }
        }
        try {
            rest(running)
        } finally {
            running?.close()
        }
        return true
    }
}
