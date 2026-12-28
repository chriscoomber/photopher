package photopher.services.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import photopher.core.ports.SaveResult
import photopher.core.ports.SettingsFile
import photopher.core.ports.SettingsLoad
import photopher.core.settings.Settings

/**
 * The user's settings while the app runs. A change is saved first and only then shown in [settings], so the screen
 * never shows a setting that would be gone at the next start. Safe to use from any thread. Made with [load].
 */
class Prefs private constructor(private val file: SettingsFile, initial: Settings) {
    private val current = MutableStateFlow(initial)

    // One update at a time, in the order asked: each starts from what the one before it left.
    private val updating = Mutex()

    /** The settings in force: always what was last loaded or saved. */
    val settings: StateFlow<Settings> get() = current

    /**
     * Saves what [transform] makes of the settings in force, then puts it in [settings]. When that is no change,
     * nothing is written. When the disk is full, or the save throws (which reaches the caller), nothing changes.
     */
    suspend fun update(transform: (Settings) -> Settings): SaveResult<Unit> = updating.withLock {
        val next = transform(current.value)
        if (next == current.value) return SaveResult.Ok(Unit)
        file.save(next).also { if (it is SaveResult.Ok) current.value = next }
    }

    companion object {
        /**
         * The settings kept in [file], or the defaults when there is no file or it can't be understood. A damaged file
         * is only passed to [reportProblem], for a technical reader: the user is told nothing, and the file stays
         * until a setting is next saved over it.
         */
        suspend fun load(file: SettingsFile, reportProblem: (String) -> Unit = System.err::println): Prefs {
            val initial = when (val loaded = file.load()) {
                is SettingsLoad.Ok -> loaded.settings
                SettingsLoad.Missing -> Settings()
                is SettingsLoad.Damaged -> {
                    reportProblem("Photopher could not read its settings, so it uses the usual ones: ${loaded.reason}")
                    Settings()
                }
            }
            return Prefs(file, initial)
        }
    }
}
