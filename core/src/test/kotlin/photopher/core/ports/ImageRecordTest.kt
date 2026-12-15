package photopher.core.ports

import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.Verdict
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ImageRecordTest {
    @Test
    fun `refuses an automatic verdict of not a photo`() {
        assertFailsWith<IllegalArgumentException> {
            ImageRecord(
                ImageFormat.JPEG,
                Fingerprint(1, 2),
                PhotoDetails(null, Camera.NOT_RECORDED, Orientation.NORMAL, null),
                1,
                Verdict.NOT_PHOTO,
            )
        }
    }
}
