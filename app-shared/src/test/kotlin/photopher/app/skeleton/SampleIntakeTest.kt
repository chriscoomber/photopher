package photopher.app.skeleton

import kotlinx.coroutines.test.runTest
import photopher.core.photo.Fingerprint
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.place.locationKeyOf
import photopher.core.ports.MetadataResult
import photopher.core.ports.SaveResult
import photopher.core.ports.ThumbResult
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SampleIntakeTest {
    private val bytes = byteArrayOf(9, 8, 7, 6)
    private val metadata = FakeMetadata()
    private val writer = FakeWriter()
    private val thumbs = FakeThumbs()
    private var resource: ByteArray? = bytes
    private val intake = SampleIntake({ resource }, metadata, writer, thumbs, UpperCaseUtf16PathKeys)

    @Test
    fun `writes the sample's row at the placeholder location`() = runTest {
        val result = intake.takeIn(BundledSample.HEIC)

        assertEquals(IntakeResult.Stored(PhotoId(42)), result)
        assertEquals(SampleLocation.of(BundledSample.HEIC), writer.written.single().first)
        assertEquals(sampleDetails, writer.written.single().second.details)
        assertEquals(metadata.detailsVersion, writer.written.single().second.detailsVersion)
    }

    @Test
    fun `uses the byte count and a zero modified time as the fingerprint`() = runTest {
        intake.takeIn(BundledSample.JPEG)

        assertEquals(Fingerprint(4, 0), writer.written.single().second.fingerprint)
    }

    @Test
    fun `makes the preview from the same bytes with the recorded orientation`() = runTest {
        intake.takeIn(BundledSample.JPEG)

        val source = thumbs.sources.single()
        assertContentEquals(bytes, source.bytes)
        assertEquals(Orientation.ROTATE_90_CW, source.orientation)
        assertEquals(PhotoId(42), source.id)
        assertEquals(UpperCaseUtf16PathKeys.locationKeyOf(SampleLocation.of(BundledSample.JPEG)), source.locationKey)
    }

    @Test
    fun `reports a missing resource as not bundled`() = runTest {
        resource = null

        assertEquals(IntakeResult.Failed(SampleProblem.NotBundled), intake.takeIn(BundledSample.JPEG))
    }

    @Test
    fun `reports unreadable details and writes nothing`() = runTest {
        metadata.result = MetadataResult.Damaged

        assertEquals(IntakeResult.Failed(SampleProblem.DetailsUnreadable), intake.takeIn(BundledSample.JPEG))
        assertTrue(writer.written.isEmpty())
    }

    @Test
    fun `reports a full disk from the catalog and makes no preview`() = runTest {
        writer.result = SaveResult.DiskFull

        assertEquals(IntakeResult.Failed(SampleProblem.DiskFull), intake.takeIn(BundledSample.JPEG))
        assertTrue(thumbs.sources.isEmpty())
    }

    @Test
    fun `reports a full disk from the preview store`() = runTest {
        thumbs.result = ThumbResult.DiskFull

        assertEquals(IntakeResult.Failed(SampleProblem.DiskFull), intake.takeIn(BundledSample.JPEG))
    }
}
