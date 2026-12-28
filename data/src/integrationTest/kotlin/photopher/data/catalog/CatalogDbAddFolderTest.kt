package photopher.data.catalog

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.async
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.ChangeSet
import photopher.core.library.TrackedFolder
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.photo.Verdict
import photopher.core.ports.DriveDetails
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.data.location
import photopher.data.opened
import photopher.data.realDispatchers
import photopher.data.record
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The catalog's writes and reads for adding a folder, against a real SQLite file in a temp folder. */
class CatalogDbAddFolderTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")
    private val drive = DriveIdentity("drive-1")

    private fun open() = CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers).opened()

    private fun folder(name: String, path: String, reachedByOuter: Boolean = false, driveIdentity: DriveIdentity = drive) =
        NewTrackedFolder(DriveDetails(driveIdentity, "Photos"), path, name, NameRules.nameKey(name), reachedByOuter, 1_000L)

    private fun ids(result: SaveResult<List<TrackedFolderId>>) = assertIs<SaveResult.Ok<List<TrackedFolderId>>>(result).value

    /** Runs [write] and gives the change set it announced. */
    private fun changeOf(catalog: CatalogDb, write: suspend () -> Unit): ChangeSet = runBlocking {
        val subscribed = CompletableDeferred<Unit>()
        val change = CoroutineScope(Dispatchers.IO).async {
            withTimeout(5_000) { catalog.changes.onSubscription { subscribed.complete(Unit) }.first() }
        }
        subscribed.await()
        write()
        change.await()
    }

    @Test
    fun `adding a folder can change existing folders' reached flags in the same transaction`() = runBlocking<Unit> {
        open().use { catalog ->
            val inner = ids(catalog.addTrackedFolders(listOf(folder("Holidays", "C:\\Pics\\Holidays")), false)).single()
            val change = changeOf(catalog) {
                catalog.addTrackedFolders(listOf(folder("Pics", "C:\\Pics")), false, mapOf(inner to true))
            }
            val holidays = catalog.trackedFolders().single { it.id == inner }
            assertEquals(true, holidays.reachedByOuter)
            assertEquals(listOf("Pics"), change.trackedFoldersAdded.map { it.name })
            assertEquals(listOf(holidays), change.trackedFoldersChanged)
        }
    }

    @Test
    fun `setting reached flags lists only the folders whose flag changed`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b) = ids(
                catalog.addTrackedFolders(
                    listOf(folder("A", "C:\\Pics\\A", reachedByOuter = true), folder("B", "C:\\Pics\\B", reachedByOuter = true)),
                    false,
                ),
            )
            val change = changeOf(catalog) { catalog.setReachedByOuter(mapOf(a to false, b to true)) }
            assertEquals(listOf(TrackedFolderId(a.value)), change.trackedFoldersChanged.map { it.id })
            assertEquals(false, catalog.trackedFolders().single { it.id == a }.reachedByOuter)
        }
    }

    @Test
    fun `setting reached flags that are already so announces nothing and still succeeds`() = runBlocking<Unit> {
        open().use { catalog ->
            val a = ids(catalog.addTrackedFolders(listOf(folder("A", "C:\\A")), false)).single()
            assertEquals(SaveResult.Ok(Unit), catalog.setReachedByOuter(mapOf(a to false, TrackedFolderId(999) to true)))
            assertEquals(listOf<TrackedFolder>(), catalog.trackedFolders().filter { it.reachedByOuter })
        }
    }

    @Test
    fun `the photo count covers the root's folders, not those kept apart, and only present photos`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.putImagesAt(
                "C:\\Pics",
                listOf(
                    ImageAtLocation(location("a.jpg", "C:\\Pics"), record()),
                    ImageAtLocation(location("b.jpg", "C:\\Pics\\2020"), record()),
                    ImageAtLocation(location("c.jpg", "C:\\Pics\\Hidden\\Wedding"), record()),
                    ImageAtLocation(location("d.jpg", "C:\\Pics\\Gone"), record()),
                    ImageAtLocation(location("e.jpg", "C:\\Pics\\Shots"), record().copy(autoVerdict = Verdict.LEFT_OUT)),
                ),
            )
            catalog.putImagesAt("C:\\PicsOld", listOf(ImageAtLocation(location("f.jpg", "C:\\PicsOld"), record())))
            DriverManager.getConnection("jdbc:sqlite:$file").use {
                it.createStatement().executeUpdate("UPDATE image_file SET presence = 'MISSING' WHERE name = 'd.jpg'")
            }
            assertEquals(2, catalog.imageCountsUnder(drive, "C:\\Pics", listOf("C:\\Pics\\Hidden\\Wedding")).photos)
            assertEquals(3, catalog.imageCountsUnder(drive, "C:\\Pics", emptyList()).photos)
            assertEquals(0, catalog.imageCountsUnder(DriveIdentity("other"), "C:\\Pics", emptyList()).photos)
        }
    }

    @Test
    fun `linking an inner folder under an outer one writes the rows between and sets its parent, once`() = runBlocking<Unit> {
        open().use { catalog ->
            // The inner folder was walked first, on its own: its row has no parent.
            catalog.putImagesAt("C:\\Photos\\Old\\Pictures", listOf(ImageAtLocation(location("a.jpg", "C:\\Photos\\Old\\Pictures"), record())))
            catalog.putImagesAt("C:\\Photos", listOf(ImageAtLocation(location("top.jpg", "C:\\Photos"), record())))
            val change = changeOf(catalog) {
                assertIs<SaveResult.Ok<Unit>>(catalog.linkInnerFolders(drive, "C:\\Photos", listOf("C:\\Photos\\Old\\Pictures")))
            }
            val byPath = catalog.loadLibrary().folders.associateBy { it.path }
            val photos = byPath.getValue("C:\\Photos")
            val old = byPath.getValue("C:\\Photos\\Old")
            assertEquals(photos.id, old.parent)
            assertEquals(old.id, byPath.getValue("C:\\Photos\\Old\\Pictures").parent)
            assertEquals(setOf("C:\\Photos\\Old", "C:\\Photos\\Old\\Pictures"), change.foldersPut.map { it.path }.toSet())
            // Already linked: nothing to write.
            val again = catalog.loadLibrary().folders
            assertIs<SaveResult.Ok<Unit>>(catalog.linkInnerFolders(drive, "C:\\Photos", listOf("C:\\Photos\\Old\\Pictures")))
            assertEquals(again, catalog.loadLibrary().folders)
        }
    }
}
