package photopher.services.photo

import photopher.core.photo.PhotoId
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.TargetSize

/** What copying a photo gave. */
sealed interface CopyResult {
    /** The picture is on the clipboard. */
    data object Copied : CopyResult

    /** The photo can't be read or decoded now (see [ImageResult.Damaged]); nothing was copied. */
    data object Damaged : CopyResult

    /** There is no file to copy (see [ImageResult.NotThere]); nothing was copied, and nothing has been done about it. */
    data object NotThere : CopyResult

    /** Another program kept the clipboard to itself; nothing was copied. */
    data object ClipboardBusy : CopyResult
}

/** Copying photos so they can be pasted into other programs. */
interface PhotoSharing {
    /** Puts photo [id] on the clipboard as a picture. Suspends while it is read, decoded and put on. */
    suspend fun copy(id: PhotoId): CopyResult
}

/**
 * Copies a photo to the clipboard as a picture, upright, scaled down to at most [MAX_COPY_PIXELS] so a huge photo
 * can't exhaust memory or the clipboard. Nothing is put on the clipboard when the photo can't be read.
 */
class Share(private val pictures: PhotoPictures, private val clipboard: Clipboard) : PhotoSharing {
    override suspend fun copy(id: PhotoId): CopyResult =
        when (val loaded = pictures.load(id, TargetSize.AtMostPixels(MAX_COPY_PIXELS))) {
            ImageResult.Damaged -> CopyResult.Damaged
            ImageResult.NotThere -> CopyResult.NotThere
            is ImageResult.Loaded -> when (clipboard.putImage(loaded.picture)) {
                ClipboardResult.Put -> CopyResult.Copied
                ClipboardResult.Busy -> CopyResult.ClipboardBusy
            }
        }

    companion object {
        /** The largest picture a copy puts on the clipboard: 24 megapixels. */
        const val MAX_COPY_PIXELS = 24_000_000L
    }
}
