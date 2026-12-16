package photopher.data

import kotlinx.coroutines.Dispatchers
import photopher.core.concurrency.AppDispatchers
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PixelSize
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.ports.ImageRecord
import java.time.LocalDateTime
import kotlin.test.assertIs

/** Real threads, as in production but without the limits. */
val realDispatchers = AppDispatchers(
    io = Dispatchers.IO,
    cpu = Dispatchers.Default,
    writer = Dispatchers.IO.limitedParallelism(1),
    library = Dispatchers.IO.limitedParallelism(1),
    ai = Dispatchers.Default,
)

fun location(name: String = "a.jpg", folder: String = "C:\\Fotos") = ImageLocation(DriveIdentity("drive-1"), folder, name)

fun record(
    size: Long = 1234,
    takenAt: LocalDateTime? = LocalDateTime.of(2021, 6, 15, 14, 30, 0),
    camera: Camera = Camera("Photopher", "Fixture One"),
    pixelSize: PixelSize? = PixelSize(512, 256),
    orientation: Orientation = Orientation.ROTATE_90_CW,
) = ImageRecord(
    ImageFormat.JPEG, Fingerprint(size, 99), PhotoDetails(takenAt, camera, orientation, pixelSize), 1, Verdict.PHOTO,
)

/** The opened store of a result that must have opened. */
fun <T> StoreOpenResult<T>.opened(): T = assertIs<StoreOpenResult.Opened<T>>(this).store
