package photopher.app.skeleton

import kotlinx.coroutines.test.runTest
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.core.ports.StoredPreview
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SampleReadBackTest {
    private val id = PhotoId(5)
    private val preview = StoredPreview(id, LocationKey("k"), Fingerprint(1, 0), byteArrayOf(1))
    private val storedDetails = sampleDetails.copy(takenAt = LocalDateTime.of(2001, 2, 3, 4, 5, 6), camera = Camera("Stored", "Camera"))
    private val bitmap = anyBitmap()

    @Test
    fun `shows what the stores hold, not what was written`() = runTest {
        val readBack = SampleReadBack(FakeReader(catalogImage(id, storedDetails)), FakeStore(preview)) { bitmap }

        val shown = assertIs<SampleOutcome.Shown>(readBack.readBack(BundledSample.JPEG, id))

        assertEquals(LocalDateTime.of(2001, 2, 3, 4, 5, 6), shown.takenAt)
        assertEquals(Camera("Stored", "Camera"), shown.camera)
        assertEquals(bitmap, shown.preview)
    }

    @Test
    fun `reports a missing row or preview as not read back`() = runTest {
        val notRead = SampleOutcome.NotShown(BundledSample.HEIC, SampleProblem.NotReadBack)

        assertEquals(notRead, SampleReadBack(FakeReader(null), FakeStore(preview)) { bitmap }.readBack(BundledSample.HEIC, id))
        assertEquals(notRead, SampleReadBack(FakeReader(catalogImage(id, storedDetails)), FakeStore(null)) { bitmap }.readBack(BundledSample.HEIC, id))
    }

    @Test
    fun `reports a preview that does not decode as not read back`() = runTest {
        val readBack = SampleReadBack(FakeReader(catalogImage(id, storedDetails)), FakeStore(preview)) { null }

        assertEquals(SampleOutcome.NotShown(BundledSample.JPEG, SampleProblem.NotReadBack), readBack.readBack(BundledSample.JPEG, id))
    }
}
