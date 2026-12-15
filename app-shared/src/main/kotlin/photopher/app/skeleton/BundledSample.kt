package photopher.app.skeleton

import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation

/** The two sample photos bundled with the app. Each is stored rotated, so showing it upright proves its own rotation rule. */
enum class BundledSample(val resourcePath: String, val fileName: String) {
    JPEG("/photopher/app/skeleton/samples/sample-jpeg.jpg", "sample-jpeg.jpg"),
    HEIC("/photopher/app/skeleton/samples/sample-heic.heic", "sample-heic.heic"),
}

/** The placeholder drive and folder the samples' rows hang off. */
object SampleLocation {
    /** The made-up drive every sample is on. */
    val DRIVE = DriveIdentity("photopher-bundled-samples")
    /** The made-up folder every sample is in. */
    const val FOLDER_PATH = "bundled-samples"

    /** Where [sample] lives in the catalog. */
    fun of(sample: BundledSample) = ImageLocation(DRIVE, FOLDER_PATH, sample.fileName)
}
