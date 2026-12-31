package photopher.services.photo

import photopher.core.photo.PhotoId
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize

/** What loading a photo's picture gave. */
sealed interface ImageResult {
    /** The picture, upright and scaled to the size asked for. */
    data class Loaded(val picture: RgbaPicture) : ImageResult

    /** The picture can't be shown: the file is there, but can't be read or decoded now. */
    data object Damaged : ImageResult

    /**
     * There is no file to read: it isn't there, or is stored only online, or its whole folder can't be reached. Nothing has been done about
     * it: only `GoneFiles` tells these apart and takes the photo out. So a picture read ahead never takes a photo away.
     */
    data object NotThere : ImageResult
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
