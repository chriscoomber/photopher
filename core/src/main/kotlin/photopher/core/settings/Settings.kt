package photopher.core.settings

import kotlinx.serialization.Serializable
import photopher.core.grouping.ShowBy

/**
 * The user's settings, as the settings file holds them. Every setting has a default, so a file written before a
 * setting existed still loads. `Settings()` is what the app uses the first time.
 */
@Serializable
data class Settings(
    /** How My photos is shown: the choice last made. */
    val showBy: ShowBy = ShowBy.FOLDER,
    /** Whether full window mode is explained each time it is entered: until the user chooses not to see it again. */
    val explainFullWindow: Boolean = true,
)
