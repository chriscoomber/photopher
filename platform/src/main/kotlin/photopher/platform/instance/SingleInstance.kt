package photopher.platform.instance

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileTime
import java.time.Instant

/** How a launch of Photopher started, as far as other running copies go. */
sealed interface InstanceStart {
    /** This is the only Photopher: it holds the lock until [instance] is closed or the process ends. */
    data class First(val instance: RunningInstance) : InstanceStart

    /** Another Photopher holds the lock; it has been asked to come to the front. This launch should exit. */
    data object AlreadyRunning : InstanceStart

    /** The lock could not be taken for another reason ([reason], for the error output). Start without the guard. */
    data class Unavailable(val reason: String) : InstanceStart
}

/**
 * Keeps Photopher to one running copy per app data folder, with an exclusive lock on `instance.lock`, and lets a
 * second launch ask the running copy to come to the front by touching `wake`. No sockets, no file watching.
 *
 * Called once, on the main thread, before any store is opened or any window made; it never waits for the lock.
 * [now] is the clock used for the wake time (a seam for tests).
 */
class SingleInstance(
    private val handover: ForegroundHandover,
    private val now: () -> Instant = Instant::now,
) {
    /**
     * Takes the lock in [appData], or, when another Photopher holds it, hands over the right to come forward and
     * then touches the wake file, in that order, so the running copy is allowed forward by the time it sees the
     * touch. Opening or locking failing for any other reason is [InstanceStart.Unavailable], never an exception.
     */
    fun acquireOrSignal(appData: Path): InstanceStart {
        val wake = appData.resolve(WAKE_FILE)
        val channel = try {
            FileChannel.open(appData.resolve(LOCK_FILE), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
        } catch (e: IOException) {
            return InstanceStart.Unavailable("the instance lock could not be opened: $e")
        }
        val lock: FileLock? = try {
            channel.tryLock()
        } catch (e: OverlappingFileLockException) {
            // Held by this same process (only seen in tests): it is running already.
            null
        } catch (e: IOException) {
            channel.close()
            return InstanceStart.Unavailable("the instance lock could not be taken: $e")
        }
        if (lock == null) {
            channel.close()
            handover.allowAnyProcessToComeForward()
            return try {
                touch(wake)
                InstanceStart.AlreadyRunning
            } catch (e: IOException) {
                // The running copy can't be asked forward; starting a second one would be worse, so still exit.
                System.err.println("Photopher is already running, but could not be asked to come forward: $e")
                InstanceStart.AlreadyRunning
            }
        }
        return InstanceStart.First(RunningInstance(channel, wake, wakeTimeOf(wake)))
    }

    /** Sets [wake]'s modified time to now, creating it if needed, and always later than the time it had. */
    private fun touch(wake: Path) {
        if (!Files.exists(wake)) Files.write(wake, ByteArray(0))
        val before = Files.getLastModifiedTime(wake).toInstant()
        val wanted = now()
        val time = if (wanted.isAfter(before)) wanted else before.plusMillis(1)
        Files.setLastModifiedTime(wake, FileTime.from(time))
    }

    internal companion object {
        const val LOCK_FILE = "instance.lock"
        const val WAKE_FILE = "wake"
        const val POLL_MILLIS = 1_000L

        /** [wake]'s modified time, or null when it does not exist or can't be read. */
        fun wakeTimeOf(wake: Path): FileTime? = try {
            Files.getLastModifiedTime(wake)
        } catch (e: NoSuchFileException) {
            null
        } catch (e: IOException) {
            null
        }
    }
}

/**
 * The running, only Photopher: holds the instance lock until [close] (or until the process ends, when the system
 * lets it go). [wakeAtStart] is the wake file's time when the lock was taken: a time left from earlier is no request.
 */
class RunningInstance internal constructor(
    private val channel: FileChannel,
    private val wake: Path,
    private val wakeAtStart: FileTime?,
) : AutoCloseable {
    /**
     * Emits once each time a second launch asks this Photopher to come to the front: the wake file's time is read
     * once a second on [io], and each time it differs from the last one seen is one request. Runs until cancelled.
     */
    fun activationRequests(io: CoroutineDispatcher): Flow<Unit> = flow {
        var seen = wakeAtStart
        while (true) {
            delay(SingleInstance.POLL_MILLIS)
            val time = SingleInstance.wakeTimeOf(wake)
            if (time != null && time != seen) {
                seen = time
                emit(Unit)
            }
        }
    }.flowOn(io)

    /** Lets the lock go (closing the channel releases it). */
    override fun close() = channel.close()
}
