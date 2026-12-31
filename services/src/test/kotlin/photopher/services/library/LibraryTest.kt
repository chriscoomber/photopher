package photopher.services.library

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.library.ChangeSet
import photopher.core.library.FolderNode
import photopher.core.library.LibraryContents
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.services.scan.FakeCatalog
import kotlin.test.assertFailsWith
import java.time.Instant
import java.time.LocalDateTime
import java.util.Collections
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibraryTest {
    private val drive = DriveIdentity("drive-1")
    private val locked = LockState.Locked(LockKind.FIRST_SCAN, 0, 0, Instant.EPOCH)

    private fun photo(id: Long, folder: Long = 1, name: String = "p$id.jpg", takenAt: LocalDateTime? = null) =
        PhotoSummary(PhotoId(id), FolderId(folder), name, PathKey(name.uppercase()), takenAt, Camera.NOT_RECORDED)

    private fun folder(id: Long, path: String, parent: Long? = null) =
        FolderNode(FolderId(id), drive, path, PathKey(path.uppercase()), parent?.let { FolderId(it) })

    private fun tracked(id: Long, path: String, name: String, reachedByOuter: Boolean = false) =
        TrackedFolder(TrackedFolderId(id), drive, path, PathKey(path.uppercase()), name, reachedByOuter)

    private fun added(vararg ids: Long) = ChangeSet(photosAdded = ids.map { photo(it) })

    private class Rig(scope: TestScope, contents: LibraryContents, lock: LockState) {
        val catalog = FakeCatalog().also { it.contents = contents }
        val changes = MutableSharedFlow<ChangeSet>(extraBufferCapacity = 64)
        val lockState = MutableStateFlow(lock)
        val library = Library(catalog, changes, { changes.emit(ChangeSet(mark = it)) }, lockState, StandardTestDispatcher(scope.testScheduler))
        val snapshot get() = library.snapshot.value
    }

    private val empty = LibraryContents(emptyList(), emptyList(), emptyList())

    private fun TestScope.rig(contents: LibraryContents = empty, lock: LockState = LockState.Idle) = Rig(this, contents, lock)

    private suspend fun TestScope.send(rig: Rig, change: ChangeSet) {
        rig.changes.emit(change)
        runCurrent()
    }

    /** Moves virtual time on by [millis] and runs everything that falls due. */
    private fun TestScope.pass(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun `loading builds the first snapshot from the catalog's photos, folders and tracked folders`() = runTest {
        val contents = LibraryContents(
            photos = listOf(photo(1), photo(2, folder = 2)),
            folders = listOf(folder(1, "/lib"), folder(2, "/lib/sub", parent = 1)),
            trackedFolders = listOf(tracked(5, "/lib", "Lib"), tracked(3, "/other", "Other")),
        )
        val rig = rig(contents)
        assertEquals(0, rig.snapshot.version)
        rig.library.start(backgroundScope)
        val snapshot = rig.snapshot
        assertEquals(1, snapshot.version)
        assertEquals(setOf(PhotoId(1), PhotoId(2)), snapshot.photos.keys)
        assertEquals(setOf(FolderId(1), FolderId(2)), snapshot.folders.keys)
        assertEquals(FolderId(1), snapshot.folders.getValue(FolderId(2)).parent)
        assertEquals(listOf(TrackedFolderId(3), TrackedFolderId(5)), snapshot.trackedFolders.map { it.id })
    }

    @Test
    fun `a change set emitted right after start is applied`() = runTest {
        val rig = rig()
        rig.library.start(backgroundScope)
        send(rig, added(7))
        assertEquals(setOf(PhotoId(7)), rig.snapshot.photos.keys)
    }

    @Test
    fun `applies added photos without reading the catalog`() = runTest {
        val rig = rig()
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosAdded = listOf(photo(1)), foldersPut = listOf(folder(1, "/lib"))))
        assertEquals(1, rig.catalog.loadLibraryCalls)
        assertEquals(0, rig.catalog.trackedFoldersCalls)
        assertEquals(0, rig.catalog.appStateCalls)
        assertEquals(1, rig.snapshot.photos.size)
    }

    @Test
    fun `applies changed photos`() = runTest {
        val taken = LocalDateTime.of(2020, 1, 2, 3, 4)
        val rig = rig(LibraryContents(listOf(photo(1)), emptyList(), emptyList()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosChanged = listOf(photo(1, takenAt = taken))))
        assertEquals(taken, rig.snapshot.photos.getValue(PhotoId(1)).takenAt)
        assertEquals(1, rig.snapshot.photos.size)
    }

    @Test
    fun `photos made missing leave the snapshot`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1), photo(2)), emptyList(), emptyList()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosMadeMissing = listOf(PhotoId(2))))
        assertEquals(setOf(PhotoId(1)), rig.snapshot.photos.keys)
    }

    @Test
    fun `returned photos come back with their summaries`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1)), emptyList(), emptyList()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosReturned = listOf(photo(5))))
        assertEquals(setOf(PhotoId(1), PhotoId(5)), rig.snapshot.photos.keys)
    }

    @Test
    fun `a replaced photo leaves and the new one takes its place`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1)), emptyList(), emptyList()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosAdded = listOf(photo(7, name = "p1.jpg")), photosReplaced = listOf(PhotoId(1))))
        assertEquals(setOf(PhotoId(7)), rig.snapshot.photos.keys)
    }

    @Test
    fun `removed photos leave the snapshot`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1), photo(2)), emptyList(), emptyList()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosRemoved = listOf(PhotoId(1))))
        assertEquals(setOf(PhotoId(2)), rig.snapshot.photos.keys)
    }

    @Test
    fun `an image that is neither a photo nor waiting is published too when it goes, or comes back`() = runTest {
        // Images left out may be showing it with the mark that made it so, and reads its list again for each new snapshot.
        val changes = listOf(
            ChangeSet(photosMadeMissing = listOf(PhotoId(9))), ChangeSet(photosReplaced = listOf(PhotoId(9))), ChangeSet(imagesNotPhotos = listOf(PhotoId(9))),
        )
        for (change in changes) {
            val rig = rig(LibraryContents(listOf(photo(1)), emptyList(), emptyList()))
            rig.library.start(backgroundScope)
            val before = rig.snapshot
            send(rig, change)
            assertEquals(before.copy(version = before.version + 1), rig.snapshot, "$change")
        }
    }

    @Test
    fun `a change set that says nothing of images, folders or albums publishes nothing new`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1)), emptyList(), emptyList()))
        rig.library.start(backgroundScope)
        val version = rig.snapshot.version
        send(rig, ChangeSet(skippedItemsReplaced = true))
        assertEquals(version, rig.snapshot.version)
    }

    @Test
    fun `counts the left-out images loaded from the catalog, which are not among the photos`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1)), emptyList(), emptyList(), leftOut = setOf(PhotoId(2), PhotoId(3))))
        rig.library.start(backgroundScope)
        assertEquals(2, rig.snapshot.leftOutCount)
        assertEquals(setOf(PhotoId(1)), rig.snapshot.photos.keys)
    }

    @Test
    fun `a photo judged again as no photo leaves the photos and is counted as left out, once`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1), photo(2)), emptyList(), emptyList()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(imagesLeftOut = listOf(PhotoId(1))))
        send(rig, ChangeSet(imagesLeftOut = listOf(PhotoId(1))))
        assertEquals(1, rig.snapshot.leftOutCount)
        assertEquals(setOf(PhotoId(2)), rig.snapshot.photos.keys)
    }

    @Test
    fun `a left-out image judged again as a photo joins the photos and leaves the count, however it comes back`() = runTest {
        val rig = rig(LibraryContents(emptyList(), emptyList(), emptyList(), leftOut = setOf(PhotoId(1), PhotoId(2), PhotoId(3))))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosChanged = listOf(photo(1))))
        send(rig, ChangeSet(photosReturned = listOf(photo(2))))
        send(rig, ChangeSet(photosAdded = listOf(photo(3))))
        assertEquals(0, rig.snapshot.leftOutCount)
        assertEquals(setOf(PhotoId(1), PhotoId(2), PhotoId(3)), rig.snapshot.photos.keys)
    }

    @Test
    fun `a left-out image made missing, replaced or removed leaves the count`() = runTest {
        val rig = rig(LibraryContents(emptyList(), emptyList(), emptyList(), leftOut = (1L..4).map { PhotoId(it) }.toSet()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosMadeMissing = listOf(PhotoId(1))))
        send(rig, ChangeSet(photosReplaced = listOf(PhotoId(2)), imagesLeftOut = listOf(PhotoId(9))))
        send(rig, ChangeSet(photosRemoved = listOf(PhotoId(3))))
        assertEquals(2, rig.snapshot.leftOutCount)
    }

    @Test
    fun `an image said to be no photo leaves the photos or the count, and is in neither`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1), photo(2)), emptyList(), emptyList(), leftOut = setOf(PhotoId(3), PhotoId(4))))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(imagesNotPhotos = listOf(PhotoId(1), PhotoId(3))))
        assertEquals(1, rig.snapshot.leftOutCount)
        assertEquals(setOf(PhotoId(2)), rig.snapshot.photos.keys)
    }

    private fun album(id: Long, name: String, vararg photos: Long) = Album(AlbumId(id), name, photos.map(::PhotoId).toSet())

    private fun place(album: Long, photo: Long) = AlbumPlace(AlbumId(album), PhotoId(photo))

    private val Rig.albums get() = snapshot.albums.values.associate { it.name to it.photos.map { photo -> photo.value }.toSet() }

    /** Photos 1 and 2 shown; image 3 is in the album too but is no photo now, or is missing. */
    private val withAlbums = LibraryContents(
        listOf(photo(1), photo(2)), emptyList(), emptyList(), albums = listOf(album(1, "Holiday", 1, 3), album(2, "Pets", 1, 2, 3), album(3, "New")),
    )

    @Test
    fun `an album holds only the photos the snapshot shows`() = runTest {
        val rig = rig(withAlbums)
        rig.library.start(backgroundScope)
        assertEquals(mapOf("Holiday" to setOf(1L), "Pets" to setOf(1L, 2L), "New" to emptySet()), rig.albums)
    }

    @Test
    fun `an image that becomes a photo is in its albums again, however its change set lists it`() = runTest {
        val ways = listOf(
            ChangeSet(photosAdded = listOf(photo(3))), ChangeSet(photosChanged = listOf(photo(3))), ChangeSet(photosReturned = listOf(photo(3))),
        )
        for (change in ways) {
            val rig = rig(withAlbums)
            rig.library.start(backgroundScope)
            send(rig, change)
            assertEquals(mapOf("Holiday" to setOf(1L, 3L), "Pets" to setOf(1L, 2L, 3L), "New" to emptySet()), rig.albums)
        }
    }

    @Test
    fun `a photo that stops being one, or goes missing, leaves every album and is back in them when it is a photo again`() = runTest {
        val leaving = listOf(
            ChangeSet(imagesLeftOut = listOf(PhotoId(1))), ChangeSet(imagesNotPhotos = listOf(PhotoId(1))), ChangeSet(photosMadeMissing = listOf(PhotoId(1))),
        )
        for (change in leaving) {
            val rig = rig(withAlbums)
            rig.library.start(backgroundScope)
            send(rig, change)
            assertEquals(mapOf("Holiday" to emptySet(), "Pets" to setOf(2L), "New" to emptySet()), rig.albums)
            send(rig, added(1))
            assertEquals(mapOf("Holiday" to setOf(1L), "Pets" to setOf(1L, 2L), "New" to emptySet()), rig.albums)
        }
    }

    @Test
    fun `a photo replaced or removed loses its album places for good`() = runTest {
        for (change in listOf(ChangeSet(photosReplaced = listOf(PhotoId(1))), ChangeSet(photosRemoved = listOf(PhotoId(1))))) {
            val rig = rig(withAlbums)
            rig.library.start(backgroundScope)
            send(rig, change)
            // No row gets a deleted row's ID again; this only shows that nothing of it was kept.
            send(rig, added(1))
            assertEquals(mapOf("Holiday" to emptySet(), "Pets" to setOf(2L), "New" to emptySet()), rig.albums)
        }
    }

    @Test
    fun `applies a new album with its first photo, and photos put in and taken back`() = runTest {
        val rig = rig(withAlbums)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(albumsAdded = listOf(album(4, "Garden", 2))))
        assertEquals(setOf(2L), rig.albums["Garden"])
        send(rig, ChangeSet(albumPlacesAdded = listOf(place(4, 1))))
        assertEquals(setOf(1L, 2L), rig.albums["Garden"])
        send(rig, ChangeSet(albumPlacesRemoved = listOf(place(4, 1))))
        assertEquals(setOf(2L), rig.albums["Garden"])
        assertEquals(setOf(1L), rig.albums["Holiday"], "its other albums keep it")
    }

    @Test
    fun `a renamed album keeps its photos, those not shown now too`() = runTest {
        val rig = rig(withAlbums)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(albumsRenamed = mapOf(AlbumId(1) to "Summer")))
        assertEquals(mapOf("Summer" to setOf(1L), "Pets" to setOf(1L, 2L), "New" to emptySet()), rig.albums)
        send(rig, added(3))
        assertEquals(setOf(1L, 3L), rig.albums["Summer"])
    }

    @Test
    fun `a deleted album goes with its places, and its photos stay, also in their other albums`() = runTest {
        val rig = rig(withAlbums)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(albumsDeleted = listOf(AlbumId(1))))
        assertEquals(mapOf("Pets" to setOf(1L, 2L), "New" to emptySet()), rig.albums)
        assertEquals(setOf(PhotoId(1), PhotoId(2)), rig.snapshot.photos.keys)
        send(rig, added(3))
        assertEquals(mapOf("Pets" to setOf(1L, 2L, 3L), "New" to emptySet()), rig.albums, "nothing brings it back")
    }

    @Test
    fun `applies new folders and changed parent links`() = runTest {
        val rig = rig(LibraryContents(emptyList(), listOf(folder(1, "/lib/sub")), emptyList()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(foldersPut = listOf(folder(2, "/lib"), folder(1, "/lib/sub", parent = 2))))
        assertEquals(setOf(FolderId(1), FolderId(2)), rig.snapshot.folders.keys)
        assertEquals(FolderId(2), rig.snapshot.folders.getValue(FolderId(1)).parent)
    }

    @Test
    fun `applies added tracked folders with their names and reached flag`() = runTest {
        val rig = rig()
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(trackedFoldersAdded = listOf(tracked(2, "/b", "Beta", reachedByOuter = true), tracked(1, "/a", "Alpha"))))
        assertEquals(listOf("Alpha", "Beta"), rig.snapshot.trackedFolders.map { it.name })
        assertEquals(listOf(false, true), rig.snapshot.trackedFolders.map { it.reachedByOuter })
    }

    @Test
    fun `applies a tracked folder's changed reached flag`() = runTest {
        val rig = rig()
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(trackedFoldersAdded = listOf(tracked(1, "/a", "Alpha"))))
        send(rig, ChangeSet(trackedFoldersChanged = listOf(tracked(1, "/a", "Alpha", reachedByOuter = true))))
        assertEquals(listOf(true), rig.snapshot.trackedFolders.map { it.reachedByOuter })
    }

    @Test
    fun `a tracked folder's new name is published at once, with everything else as it was`() = runTest {
        val rig = rig()
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(trackedFoldersAdded = listOf(tracked(1, "/a", "Alpha"), tracked(2, "/b", "Beta")), photosAdded = listOf(photo(1))))
        val before = rig.snapshot
        send(rig, ChangeSet(trackedFoldersChanged = listOf(tracked(1, "/a", "Zulu"))))
        assertEquals(before.copy(version = before.version + 1, trackedFolders = listOf(tracked(1, "/a", "Zulu"), tracked(2, "/b", "Beta"))), rig.snapshot)
    }

    @Test
    fun `a folder no longer used goes with its folders, photos and left-out images, and one that stays is linked under nothing`() = runTest {
        val inner = folder(3, "C:\\A\\B", parent = 2)
        val rig = rig(
            LibraryContents(
                listOf(photo(1, folder = 2), photo(2, folder = 3)), listOf(folder(2, "C:\\A"), inner),
                listOf(tracked(1, "C:\\A", "A"), tracked(2, "C:\\A\\B", "B", reachedByOuter = true)), leftOut = setOf(PhotoId(8), PhotoId(9)),
                albums = listOf(Album(AlbumId(1), "Best", setOf(PhotoId(1), PhotoId(2)))),
            ),
        )
        rig.library.start(backgroundScope); runCurrent()
        val alone = tracked(2, "C:\\A\\B", "B")
        send(
            rig,
            ChangeSet(
                photosRemoved = listOf(PhotoId(1), PhotoId(8)), foldersPut = listOf(inner.copy(parent = null)), foldersRemoved = listOf(FolderId(2)),
                trackedFoldersChanged = listOf(alone), trackedFoldersRemoved = listOf(TrackedFolderId(1)),
            ),
        )
        assertEquals(setOf(PhotoId(2)), rig.snapshot.photos.keys)
        assertEquals(listOf(inner.copy(parent = null)), rig.snapshot.folders.values.toList())
        assertEquals(listOf(alone), rig.snapshot.trackedFolders)
        assertEquals(1, rig.snapshot.leftOutCount)
        assertEquals(setOf(PhotoId(2)), rig.snapshot.albums.getValue(AlbumId(1)).photos)
    }

    @Test
    fun `a folder that held nothing is published as gone too`() = runTest {
        val rig = rig(LibraryContents(emptyList(), emptyList(), listOf(tracked(1, "C:\\A", "A"))))
        rig.library.start(backgroundScope); runCurrent()
        send(rig, ChangeSet(trackedFoldersRemoved = listOf(TrackedFolderId(1))))
        assertEquals(emptyList(), rig.snapshot.trackedFolders)
    }

    @Test
    fun `publishes at once when no lock is on`() = runTest {
        val rig = rig()
        rig.library.start(backgroundScope)
        send(rig, added(1))
        assertEquals(2, rig.snapshot.version)
        assertEquals(0, currentTime)
    }

    @Test
    fun `each publication raises the version by one`() = runTest {
        val rig = rig()
        rig.library.start(backgroundScope)
        val versions = mutableListOf(rig.snapshot.version)
        for (id in 1L..3L) {
            send(rig, added(id))
            versions += rig.snapshot.version
        }
        assertEquals(listOf(1L, 2L, 3L, 4L), versions)
    }

    @Test
    fun `publishes at most once every three hundred milliseconds during a lock`() = runTest {
        val rig = rig(lock = locked)
        rig.library.start(backgroundScope)
        pass(1_000)
        send(rig, added(1))
        assertEquals(2, rig.snapshot.version)
        pass(100); send(rig, added(2))
        pass(100); send(rig, added(3))
        assertEquals(2, rig.snapshot.version, "held back inside the three hundred milliseconds")
        assertEquals(setOf(PhotoId(1)), rig.snapshot.photos.keys)
        pass(100)
        assertEquals(3, rig.snapshot.version, "both held changes went out together")
        assertEquals(setOf(PhotoId(1), PhotoId(2), PhotoId(3)), rig.snapshot.photos.keys)
    }

    @Test
    fun `the last change during a lock is published within three hundred milliseconds`() = runTest {
        val rig = rig(lock = locked)
        rig.library.start(backgroundScope)
        pass(1_000)
        send(rig, added(1))
        pass(150); send(rig, added(2))
        pass(150)
        assertEquals(1_300, currentTime)
        assertTrue(PhotoId(2) in rig.snapshot.photos, "not published three hundred milliseconds after the last publication")
    }

    @Test
    fun `the first snapshot counts as a publication for the three hundred millisecond rule`() = runTest {
        val rig = rig(lock = locked)
        rig.library.start(backgroundScope)
        assertEquals(1, rig.snapshot.version)
        pass(100); send(rig, added(1))
        assertEquals(1, rig.snapshot.version, "held back: the first snapshot was published 100 ms ago")
        pass(199)
        assertEquals(1, rig.snapshot.version, "still held back just before 300 ms")
        pass(1)
        assertEquals(300, currentTime)
        assertEquals(2, rig.snapshot.version)
        assertTrue(PhotoId(1) in rig.snapshot.photos)
    }

    @Test
    fun `publishes a pending change at once when the lock ends`() = runTest {
        val rig = rig(lock = locked)
        rig.library.start(backgroundScope)
        pass(1_000)
        send(rig, added(1))
        pass(100); send(rig, added(2))
        assertEquals(2, rig.snapshot.version)
        rig.lockState.value = LockState.Idle
        runCurrent()
        assertEquals(3, rig.snapshot.version)
        assertTrue(PhotoId(2) in rig.snapshot.photos)
        // The publication that had been waiting was cancelled, so nothing more comes.
        pass(1_000)
        assertEquals(3, rig.snapshot.version)
    }

    @Test
    fun `does not publish again when a lock ends with nothing pending`() = runTest {
        val rig = rig(lock = locked)
        rig.library.start(backgroundScope)
        pass(1_000)
        send(rig, added(1))
        pass(500)
        val before = rig.snapshot.version
        rig.lockState.value = LockState.Idle
        runCurrent()
        assertEquals(before, rig.snapshot.version)
    }

    @Test
    fun `loaded and added photos carry their file name key`() = runTest {
        val rig = rig(LibraryContents(listOf(photo(1, name = "Loaded.JPG")), emptyList(), emptyList()))
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosAdded = listOf(photo(2, name = "Added.png"))))
        assertEquals(PathKey("LOADED.JPG"), rig.snapshot.photos.getValue(PhotoId(1)).nameKey)
        assertEquals(PathKey("ADDED.PNG"), rig.snapshot.photos.getValue(PhotoId(2)).nameKey)
    }

    @Test
    fun `applies and publishes on the library dispatcher`() {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "library-under-test") }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking {
                val catalog = FakeCatalog().also { it.contents = empty }
                val changes = MutableSharedFlow<ChangeSet>(extraBufferCapacity = 64)
                val library = Library(catalog, changes, { changes.emit(ChangeSet(mark = it)) }, MutableStateFlow(LockState.Idle), executor.asCoroutineDispatcher())
                library.start(scope)
                val publishedOn = Collections.synchronizedSet(mutableSetOf<String>())
                // An unconfined collector resumes on the thread that sets the new value, which is the publisher.
                val watcher = launch(Dispatchers.Unconfined) {
                    library.snapshot.collect { if (it.version >= 2) publishedOn += Thread.currentThread().name }
                }
                changes.emit(ChangeSet(photosAdded = listOf(photo(1))))
                withTimeout(10_000) { library.snapshot.first { it.version >= 2 } }
                watcher.cancel()
                // Coroutine debugging adds " @coroutine#N" to the name of a thread that is running a coroutine.
                assertEquals(setOf("library-under-test"), publishedOn.map { it.substringBefore(" ") }.toSet())
            }
        } finally {
            scope.cancel()
            executor.shutdown()
        }
    }

    // ---- Up to date at a moment asked for ----

    private val threePhotos = LibraryContents(listOf(photo(1), photo(2), photo(3)), emptyList(), emptyList())

    @Test
    fun `asked to be up to date, it publishes what still waits for the interval and gives that snapshot`() = runTest {
        val rig = rig(threePhotos, lock = locked)
        rig.library.start(backgroundScope)
        // Waits for the interval since the first publication.
        rig.changes.emit(ChangeSet(photosMadeMissing = listOf(PhotoId(2))))
        val upToDate = rig.library.upToDate()
        assertEquals(setOf(PhotoId(1), PhotoId(3)), upToDate.snapshot.photos.keys)
        assertEquals(rig.snapshot, upToDate.snapshot)
        assertEquals(listOf("p2.jpg"), upToDate.wentAway.map { it.fileName })
        assertEquals(0, currentTime, "it must not wait for the interval")
    }

    @Test
    fun `asked to be up to date when nothing changed, it gives the snapshot there is, at once`() = runTest {
        val rig = rig(threePhotos, lock = locked)
        rig.library.start(backgroundScope)
        val before = rig.snapshot
        val upToDate = rig.library.upToDate()
        assertEquals(before, upToDate.snapshot)
        assertEquals(emptyList(), upToDate.wentAway)
    }

    @Test
    fun `photos gone, replaced or judged no photo by a check went away, whatever came between`() = runTest {
        val rig = rig(threePhotos, lock = locked)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosMadeMissing = listOf(PhotoId(1))))
        pass(1_000)
        send(rig, ChangeSet(photosReplaced = listOf(PhotoId(2)), photosAdded = listOf(photo(4, name = "p2.jpg"))))
        send(rig, ChangeSet(imagesLeftOut = listOf(PhotoId(3), PhotoId(50))))
        assertEquals(setOf(PhotoId(1), PhotoId(2), PhotoId(3)), rig.library.upToDate().wentAway.map { it.id }.toSet())
    }

    @Test
    fun `photos the user took out, of a folder no longer used, or changed did not go away`() = runTest {
        val rig = rig(threePhotos, lock = locked)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(imagesNotPhotos = listOf(PhotoId(1)), photosRemoved = listOf(PhotoId(2)), photosChanged = listOf(photo(3))))
        assertEquals(emptyList(), rig.library.upToDate().wentAway)
    }

    @Test
    fun `a photo the user found gone herself leaves the library, but no check tells that it went away, whichever side of the check it comes`() = runTest {
        val rig = rig(threePhotos, lock = locked)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosFoundGone = listOf(PhotoId(1))))
        val before = rig.library.upToDate()
        assertEquals(setOf(PhotoId(2), PhotoId(3)), before.snapshot.photos.keys)
        assertEquals(emptyList(), before.wentAway)
        send(rig, ChangeSet(photosFoundGone = listOf(PhotoId(2)), photosMadeMissing = listOf(PhotoId(3))))
        assertEquals(listOf(PhotoId(3)), rig.library.upToDate().wentAway.map { it.id })
    }

    @Test
    fun `a photo that is back did not go away`() = runTest {
        val rig = rig(threePhotos, lock = locked)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosMadeMissing = listOf(PhotoId(1))))
        send(rig, ChangeSet(photosReturned = listOf(photo(1))))
        assertEquals(emptyList(), rig.library.upToDate().wentAway)
    }

    @Test
    fun `each time tells only what went away since the time before`() = runTest {
        val rig = rig(threePhotos, lock = locked)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosMadeMissing = listOf(PhotoId(1))))
        rig.library.upToDate()
        send(rig, ChangeSet(photosMadeMissing = listOf(PhotoId(2))))
        assertEquals(listOf(PhotoId(2)), rig.library.upToDate().wentAway.map { it.id })
    }

    @Test
    fun `asked to be up to date after it has stopped following, it fails instead of waiting for ever`() = runTest {
        val rig = rig(threePhotos)
        val following = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        rig.library.start(following)
        following.cancel()
        runCurrent()
        assertFailsWith<Exception> { rig.library.upToDate() }
    }

    @Test
    fun `it tells which photos' files were read again since the time before, less those that have gone`() = runTest {
        val rig = rig(threePhotos, lock = locked)
        rig.library.start(backgroundScope)
        send(rig, ChangeSet(photosChanged = listOf(photo(1), photo(2)), photosAdded = listOf(photo(4))))
        send(rig, ChangeSet(photosMadeMissing = listOf(PhotoId(2))))
        assertEquals(setOf(PhotoId(1)), rig.library.upToDate().changed)
        assertEquals(emptySet(), rig.library.upToDate().changed)
    }
}
