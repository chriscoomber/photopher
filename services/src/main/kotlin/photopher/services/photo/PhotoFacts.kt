package photopher.services.photo

import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.ports.CatalogReader
import java.time.LocalDateTime

/**
 * What the details panel says about a photo, as the catalog recorded it at the last check: when it was taken (null
 * when not recorded), the camera, the file's own name and the full place of its folder.
 */
data class PhotoFacts(val takenAt: LocalDateTime?, val camera: Camera, val fileName: String, val folderPlace: String)

/** Where the photo view's details come from. */
interface PhotoFactsSource {
    /** The facts of photo [id], or null when the catalog no longer has it. Reads on the catalog's IO context. */
    suspend fun facts(id: PhotoId): PhotoFacts?
}

/** Reads a photo's facts from its catalog row. An unexpected catalog failure is thrown. */
class CatalogPhotoFacts(private val catalog: CatalogReader) : PhotoFactsSource {
    override suspend fun facts(id: PhotoId): PhotoFacts? {
        val image = catalog.image(id) ?: return null
        val details = image.record.details
        return PhotoFacts(details.takenAt, details.camera, image.location.fileName, image.location.folderPath)
    }
}
