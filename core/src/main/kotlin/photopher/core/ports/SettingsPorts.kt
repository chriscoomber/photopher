package photopher.core.ports

import photopher.core.settings.Settings

/** What reading the settings file gave. */
sealed interface SettingsLoad {
    /** The file was read. */
    data class Ok(val settings: Settings) : SettingsLoad

    /** There is no file: nothing has been saved yet. */
    data object Missing : SettingsLoad

    /** There is a file, but it can't be read or understood; [reason] is for a technical reader. It is left as it is. */
    data class Damaged(val reason: String) : SettingsLoad
}

/** Port for the file that keeps the user's settings between runs. Its methods switch to their own context. */
interface SettingsFile {
    /** Reads the file. Never throws for a file it can't read or understand: that is [SettingsLoad.Damaged]. */
    suspend fun load(): SettingsLoad

    /**
     * Replaces the whole file with [settings], in one step: afterwards the file is either the old one or the new one,
     * never a part of either. One call at a time: the caller keeps saves apart.
     * @throws java.io.IOException when it can't be written for any reason but a full disk
     */
    suspend fun save(settings: Settings): SaveResult<Unit>
}
