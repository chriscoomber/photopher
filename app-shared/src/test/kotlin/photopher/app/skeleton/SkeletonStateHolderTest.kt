package photopher.app.skeleton

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.core.place.UnchangedPathKeys
import photopher.core.ports.MetadataResult
import photopher.core.ports.StoredPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class SkeletonStateHolderTest {
    private val storedPreview = StoredPreview(PhotoId(42), LocationKey("k"), Fingerprint(1, 0), byteArrayOf(1))

    /** A holder over a real intake and read-back whose ports are fakes that succeed unless told otherwise. */
    private fun holder(
        scope: TestScope,
        resource: (String) -> ByteArray? = { byteArrayOf(1) },
        metadata: FakeMetadata = FakeMetadata(),
        writer: FakeWriter = FakeWriter(),
    ) = SkeletonStateHolder(
        SampleIntake({ resource(it) }, metadata, writer, FakeThumbs(), UnchangedPathKeys),
        SampleReadBack(FakeReader(catalogImage(PhotoId(42), sampleDetails)), FakeStore(storedPreview)) { anyBitmap() },
        scope,
    )

    @Test
    fun `starts in the working state`() = runTest {
        assertEquals(SkeletonState.Working, holder(this).state.value)
    }

    @Test
    fun `shows both samples in order once they are read back`() = runTest {
        val holder = holder(this)

        holder.start()
        advanceUntilIdle()

        val done = assertIs<SkeletonState.Done>(holder.state.value)
        assertEquals(BundledSample.entries, done.samples.map { it.sample })
        done.samples.forEach { assertIs<SampleOutcome.Shown>(it) }
    }

    @Test
    fun `shows a sample as not shown with its reason when it fails`() = runTest {
        val holder = holder(this, metadata = FakeMetadata(MetadataResult.Damaged))

        holder.start()
        advanceUntilIdle()

        val done = assertIs<SkeletonState.Done>(holder.state.value)
        assertEquals(SampleOutcome.NotShown(BundledSample.JPEG, SampleProblem.DetailsUnreadable), done.samples[0])
    }

    @Test
    fun `shows the other sample when one fails unexpectedly`() = runTest {
        val holder = holder(this, resource = { path -> if (path.endsWith(".jpg")) error("boom") else byteArrayOf(1) })

        holder.start()
        advanceUntilIdle()

        val done = assertIs<SkeletonState.Done>(holder.state.value)
        assertEquals(SampleOutcome.NotShown(BundledSample.JPEG, SampleProblem.Unexpected("boom")), done.samples[0])
        assertIs<SampleOutcome.Shown>(done.samples[1])
    }

    @Test
    fun `starts only once when asked twice`() = runTest {
        val writer = FakeWriter()
        val holder = holder(this, writer = writer)

        holder.start()
        holder.start()
        advanceUntilIdle()

        assertEquals(BundledSample.entries.size, writer.written.size)
    }
}
