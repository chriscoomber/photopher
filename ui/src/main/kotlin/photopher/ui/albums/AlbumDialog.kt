package photopher.ui.albums

import photopher.core.album.AlbumId
import photopher.core.photo.PhotoId
import photopher.ui.dialogs.NameBoxState

/** An album of the add-a-photo dialog: how many photos it shows, and whether it [holdsIt] already, so can't be chosen. */
data class AlbumChoice(val id: AlbumId, val name: String, val photoCount: Int, val holdsIt: Boolean)

/** The dialogs about albums. Only one is ever open. */
sealed interface AlbumDialog {
    /** True while the main button works, so Enter in the name box presses it. */
    val mainEnabled: Boolean

    /** "Add this photo to which album?": [photo] is the one she was looking at. */
    data class AddPhoto(val photo: PhotoId, val albums: List<AlbumChoice>) : AlbumDialog {
        /** It has no main button: every album is as good a choice. */
        override val mainEnabled: Boolean get() = false
    }

    /** "New album", with its name box. [photo] goes into the album as it is made; null when it is made from the side bar. */
    data class NameIt(val name: NameBoxState, val photo: PhotoId?) : AlbumDialog {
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
