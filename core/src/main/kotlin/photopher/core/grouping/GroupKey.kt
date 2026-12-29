package photopher.core.grouping

import photopher.core.place.FolderId

/**
 * What identifies one level of My photos, the top levels included. Every key belongs to one way of showing the
 * photos ([showBy]), so a key alone says which level is meant.
 *
 * A level has at most one set of photos beside its tiles, so the key also identifies that set, for example for the
 * photo view to step through: a folder's, month's or model's own photos, the loose ones whose detail is not known, or all photos.
 */
sealed interface GroupKey {
    /** The way of showing photos this level belongs to. */
    val showBy: ShowBy

    /**
     * The top level of [showBy]. Its photos are the loose ones: those with no date by date taken, those with no camera
     * make by camera. By folder it never has any. As one list of all photos it is the only level, and has them all.
     */
    data class Top(override val showBy: ShowBy) : GroupKey

    /** The level showing one folder: for a combined chain, its last folder. */
    data class Folder(val folder: FolderId) : GroupKey {
        override val showBy get() = ShowBy.FOLDER
    }

    /** The months of one [year]. It never has photos of its own: a date always has its month. */
    data class Year(val year: Int) : GroupKey {
        override val showBy get() = ShowBy.DATE_TAKEN
    }

    /** The photos taken in one [month] of one [year]. */
    data class Month(val year: Int, val month: java.time.Month) : GroupKey {
        override val showBy get() = ShowBy.DATE_TAKEN
    }

    /** The models of one camera [make], as recorded. Its photos are the loose ones with no model recorded. */
    data class CameraMake(val make: String) : GroupKey {
        override val showBy get() = ShowBy.CAMERA
    }

    /** The photos taken with one camera [model] of one [make], both as recorded. */
    data class CameraModel(val make: String, val model: String) : GroupKey {
        override val showBy get() = ShowBy.CAMERA
    }
}
