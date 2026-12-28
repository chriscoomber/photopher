package photopher.services.review

import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.ports.CatalogWriter
import photopher.core.ports.ChoiceMade
import photopher.core.ports.SaveResult

/** One mark the user made, on one image or on a whole folder's: the choices it made, which is what its Undo takes back. */
data class Mark(val choices: List<ChoiceMade>) {
    /** The images the mark changed; empty when there was nothing left to change. */
    val images: Set<PhotoId> get() = choices.mapTo(LinkedHashSet()) { it.id }
}

/**
 * Saying which images are photos and which are not. Each call is one catalog write, takes effect at once and turns no
 * lock on; no file is touched. An image that is not in the state the mark is for (marked meanwhile, or gone) is left
 * alone. A full disk changes nothing and is returned; any other failure is thrown, with nothing changed.
 */
interface ImageMarks {
    /** **It's a photo**: the waiting image [id] becomes a photo. Its preview is made in the background. */
    suspend fun markPhoto(id: PhotoId): SaveResult<Mark>

    /** **Not a photo** on one waiting image or a folder's: those of [ids] still waiting are shown nowhere from now on. */
    suspend fun markNotPhotos(ids: List<PhotoId>): SaveResult<Mark>

    /** **Not a photo** on a photo being looked at: [id] leaves the photos and waits among the left-out images. */
    suspend fun takeOut(id: PhotoId): SaveResult<Mark>

    /**
     * Puts every image of [mark] back exactly as it was before it, the user's earlier choice included. An image that
     * has gone, or has been given another choice since, is left alone. A photo that is one again gets its preview remade.
     * Gives whether anything was put back.
     */
    suspend fun undo(mark: Mark): SaveResult<Boolean>
}

/** Marks images in the catalog, and has [previews] make the preview of each image that becomes a photo. */
class Marks(private val catalog: CatalogWriter, private val previews: PhotoPreviews) : ImageMarks {
    override suspend fun markPhoto(id: PhotoId): SaveResult<Mark> =
        choose(listOf(id), Verdict.LEFT_OUT, Verdict.PHOTO).also { saved ->
            if (saved is SaveResult.Ok) saved.value.images.forEach(previews::start)
        }

    override suspend fun markNotPhotos(ids: List<PhotoId>): SaveResult<Mark> = choose(ids, Verdict.LEFT_OUT, Verdict.NOT_PHOTO)

    override suspend fun takeOut(id: PhotoId): SaveResult<Mark> = choose(listOf(id), Verdict.PHOTO, Verdict.LEFT_OUT)

    override suspend fun undo(mark: Mark): SaveResult<Boolean> =
        catalog.undoChoices(mark.choices).also { saved ->
            // Only an image taken out of the photos was one before its mark; the others go back to waiting.
            if (saved is SaveResult.Ok) mark.choices.filter { it.now == Verdict.LEFT_OUT }.forEach { previews.start(it.id) }
        }

    private suspend fun choose(ids: List<PhotoId>, from: Verdict, choice: Verdict): SaveResult<Mark> =
        when (val saved = catalog.chooseImages(ids, from, choice)) {
            is SaveResult.Ok -> SaveResult.Ok(Mark(saved.value))
            SaveResult.DiskFull -> SaveResult.DiskFull
        }
}
