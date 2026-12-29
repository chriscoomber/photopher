package photopher.core.grouping

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The ways My photos can be shown: what its top level's groups are, in the order of the choices on screen. The serial names are what the settings file
 * holds, so they must never change once released.
 */
@Serializable
enum class ShowBy {
    /** By the folders the photos are in. */
    @SerialName("folder")
    FOLDER,

    /** By the year, then the month, recorded in each photo. */
    @SerialName("dateTaken")
    DATE_TAKEN,

    /** By the camera make, then the model, recorded in each photo. */
    @SerialName("camera")
    CAMERA,

    /** Every photo in one list, with no groups. Always the last choice. */
    @SerialName("allPhotos")
    ALL_PHOTOS,
}
