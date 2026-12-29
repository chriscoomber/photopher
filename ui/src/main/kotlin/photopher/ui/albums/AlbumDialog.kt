package photopher.ui.albums

import photopher.core.album.AlbumId
import photopher.core.photo.PhotoId
import photopher.ui.dialogs.NameBoxState

/** An album of the add-to-album dialog: how many photos it shows, and whether it [holdsThem] all already, so can't be chosen. */
data class AlbumChoice(val id: AlbumId, val name: String, val photoCount: Int, val holdsThem: Boolean)

/** What is being added to an album. */
sealed interface PhotosToAdd {
    val photos: Set<PhotoId>

    /** The [photo] she is looking at. */
    data class Open(val photo: PhotoId) : PhotosToAdd {
        override val photos: Set<PhotoId> get() = setOf(photo)
    }

    /** The [photos] she has selected. */
    data class Selected(override val photos: Set<PhotoId>) : PhotosToAdd
}

/** The dialogs about albums. Only one is ever open. */
sealed interface AlbumDialog {
    /** True while the main button works, so Enter in the name box presses it. */
    val mainEnabled: Boolean

    /** "Add this photo to which album?", or as many as she has selected. */
    data class AddPhotos(val what: PhotosToAdd, val albums: List<AlbumChoice>) : AlbumDialog {
        /** It has no main button: every album is as good a choice. */
        override val mainEnabled: Boolean get() = false
    }

    /** "New album", with its name box. [adding] goes into the album as it is made; null when it is made from the side bar. */
    data class NameIt(val name: NameBoxState, val adding: PhotosToAdd?) : AlbumDialog {
        override val mainEnabled: Boolean get() = name.canConfirm
    }

    /** "Rename album", with the name box holding what [album] is called now. */
    data class Rename(val album: AlbumId, val name: NameBoxState) : AlbumDialog {
        override val mainEnabled: Boolean get() = name.canConfirm
    }

    /** "Delete the album?": the album called [name], showing [photoCount] photos. A risky dialog: **Cancel** is the emphasised button. */
    data class Delete(val album: AlbumId, val name: String, val photoCount: Int) : AlbumDialog {
        override val mainEnabled: Boolean get() = true
    }
}
