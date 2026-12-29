package photopher.data.catalog

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.ChangeSet
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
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
import java.sql.SQLException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Changing what a tracked folder is called, against a real SQLite file in a temp folder. */
class CatalogDbRenameFolderTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")

    private fun open(properties: Map<String, String> = emptyMap()) =
        CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers, properties).opened()

    /** Tracks `C:\<name>` under each of [names]; gives the ids. */
    private suspend fun CatalogDb.track(vararg names: String): List<TrackedFolderId> = assertIs<SaveResult.Ok<List<TrackedFolderId>>>(
        addTrackedFolders(
            names.map { NewTrackedFolder(DriveDetails(DriveIdentity("drive-1"), "Photos"), "C:\\$it", it, NameRules.nameKey(it), false, 1_000L) },
            completingWelcome = false,
        ),
    ).value

    private suspend fun CatalogDb.rename(id: TrackedFolderId, name: String) = renameTrackedFolder(id, name, NameRules.nameKey(name))

    private suspend fun CatalogDb.names() = trackedFolders().map { it.name }

    /** Every change set [write] announces. */
    private suspend fun CatalogDb.changesOf(write: suspend () -> Unit): List<ChangeSet> {
        val seen = CopyOnWriteArrayList<ChangeSet>()
        val subscribed = CompletableDeferred<Unit>()
        val scope = CoroutineScope(Dispatchers.IO + Job())
        scope.launch { changes.onSubscription { subscribed.complete(Unit) }.collect { seen += it } }
        subscribed.await()
        write()
        // A last write whose change set says that every one before it has arrived.
        completeWelcome()
        withTimeout(5_000) { while (seen.none { it.appState != null }) delay(5) }
        scope.cancel()
        return seen.filter { it.appState == null }
    }

    @Test
    fun `a new name is stored and announced with the folder otherwise as it was, and holds after reopening`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.putImagesAt("C:\\Holidays", listOf(ImageAtLocation(location("a.jpg", "C:\\Holidays"), record())))
            val holidays = catalog.track("Holidays", "Other").first()
            val before = catalog.trackedFolders().first()
            val library = catalog.loadLibrary()
            val changes = catalog.changesOf { assertEquals(SaveResult.Ok(true), catalog.rename(holidays, "Summer")) }
            val renamed = before.copy(name = "Summer")
            assertEquals(listOf(ChangeSet(trackedFoldersChanged = listOf(renamed))), changes)
            assertEquals(renamed, catalog.trackedFolders().first())
            assertEquals(library.photos, catalog.loadLibrary().photos)
            assertEquals(library.folders, catalog.loadLibrary().folders)
        }
        open().use { assertEquals(listOf("Summer", "Other"), it.names()) }
    }

    @Test
    fun `a folder can keep its name or take it in other capitals`() = runBlocking<Unit> {
        open().use { catalog ->
            val id = catalog.track("Holidays").single()
            for (name in listOf("Holidays", "HOLIDAYS")) {
                assertEquals(SaveResult.Ok(true), catalog.rename(id, name))
                assertEquals(listOf(name), catalog.names())
            }
        }
    }

    @Test
    fun `a name given up can be used by another folder`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b) = catalog.track("A", "B")
            catalog.rename(a, "C")
            assertEquals(SaveResult.Ok(true), catalog.rename(b, "a"))
            assertEquals(listOf("C", "a"), catalog.names())
        }
    }

    @Test
    fun `another folder's name is refused as a mistake and changes nothing`() = runBlocking<Unit> {
        open().use { catalog ->
            val (_, b) = catalog.track("A", "B")
            assertThrows<SQLException> { runBlocking { catalog.rename(b, "a") } }
            assertEquals(listOf("A", "B"), catalog.names())
        }
    }

    @Test
    fun `a folder that is not there changes and announces nothing`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.track("A")
            assertEquals(emptyList(), catalog.changesOf { assertEquals(SaveResult.Ok(false), catalog.rename(TrackedFolderId(999), "B")) })
        }
    }

    @Test
    fun `a full disk changes nothing`() = runBlocking<Unit> {
        open().use { it.track("A") }
        val pages = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("VACUUM")
                statement.executeQuery("PRAGMA page_count").use { it.next(); it.getLong(1) }
            }
        }
        open(mapOf("max_page_count" to pages.toString())).use { catalog ->
            val id = catalog.trackedFolders().single().id
            // Longer than any real name, so that it needs a new page.
            assertEquals(SaveResult.DiskFull, catalog.renameTrackedFolder(id, "x".repeat(20_000), "x"))
            assertEquals(listOf("A"), catalog.names())
        }
    }
}
