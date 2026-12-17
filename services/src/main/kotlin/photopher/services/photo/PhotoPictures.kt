package photopher.services.photo

import photopher.core.photo.PhotoId
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize

/** What loading a photo's picture gave. */
sealed interface ImageResult {
    /** The picture, upright and scaled to the size asked for. */
    data class Loaded(val picture: RgbaPicture) : ImageResult

    /**
     * The picture can't be shown: the file can't be read or decoded now. Until the gone-file and unreachable
     * features exist, a file that has gone, is stored only online or can't be reached gives this too.
     */
    data object Damaged : ImageResult
}

/** The pictures of photos, for the photo view and the clipboard. */
interface PhotoPictures {
    /**
     * The picture of photo [id] as its file is now, upright, scaled to [target]. Suspends while the file is read
     * and decoded; switches context itself. An unexpected failure (the catalog can't be read) is thrown.
     */
    suspend fun load(id: PhotoId, target: TargetSize): ImageResult

    /**
     * Starts decoding the pictures of [ids] (the neighbours of the photo on screen) at [target] in the background,
     * so stepping to one of them is quick. Pictures of photos that are no longer neighbours are stopped and let go.
     * Returns at once; safe to call from the UI thread.
     */
    fun prefetch(ids: List<PhotoId>, target: TargetSize)
}
