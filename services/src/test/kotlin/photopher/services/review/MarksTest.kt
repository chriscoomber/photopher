package photopher.services.review

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import io.mockk.mockk
import photopher.core.files.FileResult
import photopher.core.photo.Fingerprint
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.CatalogImage
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.ChoiceMade
import photopher.core.ports.PreviewSource
import photopher.core.ports.RenderResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailMaker
import photopher.services.photo.FakePhotoCatalog
import photopher.services.photo.FakePhotoFiles
import photopher.services.photo.FakePhotoMetadata
import photopher.services.photo.photoBytes
import photopher.services.photo.photoPath
import photopher.services.scan.FakePreviews
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Marking images as photos or not, undoing it, and the previews of those that become photos. */
@OptIn(ExperimentalCoroutinesApi::class)
class MarksTest {
    /** Choices kept in memory by the real catalog's rules; [diskFull] refuses every write. */
    private class Choices(private val rows: FakePhotoCatalog) : CatalogReader by rows, CatalogWriter by mockk<CatalogWriter>() {
        var diskFull = false
        var writes = 0

        fun choiceOf(id: Long): Verdict? = rows.rows.getValue(PhotoId(id)).choice

        override suspend fun chooseImages(ids: List<PhotoId>, from: Verdict, choice: Verdict): SaveResult<List<ChoiceMade>> {
            if (diskFull) return SaveResult.DiskFull
            writes++
            return SaveResult.Ok(ids.mapNotNull { rows.rows[it] }.filter { it.verdict == from }.map { put(it, choice); ChoiceMade(it.id, it.choice, choice) })
        }

        override suspend fun undoChoices(choices: List<ChoiceMade>): SaveResult<Boolean> {
            if (diskFull) return SaveResult.DiskFull
            writes++
            val undone = choices.filter { rows.rows[it.id]?.choice == it.now }
            undone.forEach { put(rows.rows.getValue(it.id), it.before) }
            return SaveResult.Ok(undone.isNotEmpty())
        }

        private fun put(row: CatalogImage, choice: Verdict?) { rows.rows[row.id] = row.copy(choice = choice) }
    }

    /** Stores the source's bytes as the preview; bytes ending in 0 are damaged. [gate], when set, holds each one before it is stored. */
    private class Maker(private val store: FakePreviews) : ThumbnailMaker {
        val made = mutableListOf<PreviewSource>()
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun make(source: PreviewSource): ThumbResult {
            made += source
            gate?.await()
            if (source.bytes.last() == 0.toByte()) return ThumbResult.Damaged
            return when (store.put(StoredPreview(source.id, source.locationKey, source.fingerprint, source.bytes))) {
                is SaveResult.Ok -> ThumbResult.Made
                SaveResult.DiskFull -> ThumbResult.DiskFull
            }
        }

        override suspend fun render(picture: RgbaPicture): RenderResult = error("unused")
    }

    private val rows = FakePhotoCatalog()
    private val catalog = Choices(rows)
    private val files = FakePhotoFiles()
    private val store = FakePreviews()
    private val maker = Maker(store)
    private val problems = mutableListOf<String>()

    private fun TestScope.marks() = Marks(
        catalog, PhotoPreviews(catalog, files, FakePhotoMetadata(), maker, store, UpperCaseUtf16PathKeys, backgroundScope) { problems += it },
    )

    private fun waiting(id: Long, choice: Verdict? = null) {
        rows.add(id, "$id.png", verdict = Verdict.LEFT_OUT, choice = choice)
        files.put(photoPath("$id.png"), photoBytes(orientationCode = 6, marker = 9), modifiedAt = 77)
    }

    private fun photo(id: Long) {
        rows.add(id, "$id.png")
        files.put(photoPath("$id.png"), photoBytes(1, 9))
    }

    private fun preview(id: Long) = store.byId[PhotoId(id)]

    private fun SaveResult<Mark>.mark(): Mark = assertIs<SaveResult.Ok<Mark>>(this).value

    // ---- Marks ----

    @Test
    fun `an image marked as a photo is one, and gets a preview of its file as it is now`() = runTest {
        waiting(1)
        val mark = marks().markPhoto(PhotoId(1)).mark()
        assertEquals(setOf(PhotoId(1)), mark.images)
        assertEquals(Verdict.PHOTO, catalog.choiceOf(1))
        assertNull(preview(1), "the mark does not wait for the preview")
        runCurrent()
        assertEquals(Fingerprint(4, 77), assertNotNull(preview(1)).fingerprint)
        assertEquals(Orientation.ROTATE_90_CW, maker.made.single().orientation)
    }

    @Test
    fun `images marked as not photos are marked in one write, those no longer waiting left alone, and none is opened`() = runTest {
        waiting(1); waiting(2); photo(3)
        val mark = marks().markNotPhotos(listOf(PhotoId(1), PhotoId(2), PhotoId(3))).mark()
        runCurrent()
        assertEquals(setOf(PhotoId(1), PhotoId(2)), mark.images)
        assertEquals(listOf(Verdict.NOT_PHOTO, Verdict.NOT_PHOTO, null), (1L..3).map(catalog::choiceOf))
        assertEquals(1, catalog.writes)
        assertEquals(0, files.reads.size)
    }

    @Test
    fun `a photo taken out waits to be checked, and undo makes it a photo again with a preview`() = runTest {
        photo(1)
        val marks = marks()
        val mark = marks.takeOut(PhotoId(1)).mark()
        runCurrent()
        assertEquals(Verdict.LEFT_OUT, catalog.choiceOf(1))
        assertEquals(0, files.reads.size)
        assertEquals(SaveResult.Ok(true), marks.undo(mark)); runCurrent()
        assertEquals(SaveResult.Ok(false), marks.undo(mark), "nothing is left to undo")
        assertNull(catalog.choiceOf(1))
        assertNotNull(preview(1))
    }

    @Test
    fun `undo of a mark on an image taken out earlier leaves it waiting, with no preview`() = runTest {
        photo(1)
        val marks = marks()
        marks.takeOut(PhotoId(1))
        for (mark in listOf<suspend () -> SaveResult<Mark>>({ marks.markPhoto(PhotoId(1)) }, { marks.markNotPhotos(listOf(PhotoId(1))) })) {
            val made = mark().mark()
            // The preview store drops it on the undo's change set, as the real one does.
            runCurrent(); store.remove(listOf(PhotoId(1)))
            marks.undo(made); runCurrent()
            assertEquals(Verdict.LEFT_OUT, catalog.choiceOf(1))
            assertNull(preview(1))
        }
    }

    @Test
    fun `a full disk is told to the caller, changes nothing and makes no preview`() = runTest {
        waiting(1); photo(2)
        val marks = marks()
        val made = marks.takeOut(PhotoId(2)).mark()
        catalog.diskFull = true
        assertEquals(SaveResult.DiskFull, marks.markPhoto(PhotoId(1)))
        assertEquals(SaveResult.DiskFull, marks.markNotPhotos(listOf(PhotoId(1))))
        assertEquals(SaveResult.DiskFull, marks.undo(made))
        runCurrent()
        assertEquals(listOf(null, Verdict.LEFT_OUT), (1L..2).map(catalog::choiceOf))
        assertEquals(0, files.reads.size)
    }

    // ---- Previews ----

    @Test
    fun `a preview that finishes after the image stopped being a photo is not left in the store`() = runTest {
        waiting(1); waiting(2)
        val marks = marks()
        maker.gate = CompletableDeferred()
        val first = marks.markPhoto(PhotoId(1)).mark()
        marks.markPhoto(PhotoId(2)); runCurrent()
        assertEquals(2, maker.made.size)
        marks.undo(first)
        marks.takeOut(PhotoId(2))
        maker.gate!!.complete(Unit); runCurrent()
        assertEquals(emptySet(), store.byId.keys)
    }

    @Test
    fun `an image marked again while its first preview is still being made ends with a preview`() = runTest {
        waiting(1)
        val marks = marks()
        val gate = CompletableDeferred<Unit>().also { maker.gate = it }
        val first = marks.markPhoto(PhotoId(1)).mark(); runCurrent()
        marks.undo(first)
        marks.markPhoto(PhotoId(1)); runCurrent()
        assertEquals(1, maker.made.size, "the second waits for the first")
        gate.complete(Unit); runCurrent()
        assertNotNull(preview(1))
        assertEquals(2, maker.made.size)
    }

    @Test
    fun `an image whose preview can't be made stays a photo, without one`() = runTest {
        waiting(1); waiting(2); waiting(3)
        files.put(photoPath("1.png"), photoBytes(1, 0))
        files.fail(photoPath("2.png"), FileResult.Absent)
        val marks = marks()
        for (id in 1L..2) marks.markPhoto(PhotoId(id))
        runCurrent()
        assertEquals(emptyList(), problems, "neither is Photopher's own failure")
        store.diskFull = true
        marks.markPhoto(PhotoId(3)); runCurrent()
        assertEquals(1, problems.size)
        assertEquals(List(3) { Verdict.PHOTO }, (1L..3).map(catalog::choiceOf))
        assertEquals(emptySet(), store.byId.keys)
    }

    @Test
    fun `an image stored only online stays a photo, and is neither asked for, decoded nor given a preview`() = runTest {
        waiting(1)
        files.onlineOnly.add(photoPath("1.png"))
        marks().markPhoto(PhotoId(1)).mark(); runCurrent()
        assertEquals(Verdict.PHOTO, catalog.choiceOf(1))
        assertEquals(0, files.readsOf(photoPath("1.png")))
        assertEquals(emptyList(), maker.made)
        assertEquals(emptySet(), store.byId.keys)
        assertEquals(emptyList(), problems)
    }

    @Test
    fun `an unexpected failure while making a preview is reported and stops nothing else`() = runTest {
        waiting(1); waiting(2)
        val marks = marks()
        marks.markPhoto(PhotoId(1))
        rows.failWith = IllegalStateException("broken catalog"); runCurrent()
        assertEquals(1, problems.size)
        rows.failWith = null
        marks.markPhoto(PhotoId(2)); runCurrent()
        assertNotNull(preview(2))
    }
}
