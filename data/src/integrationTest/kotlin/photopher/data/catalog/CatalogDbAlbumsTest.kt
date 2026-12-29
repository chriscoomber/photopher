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
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.album.PhotosPut
import photopher.core.library.ChangeSet
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.SaveResult
import photopher.core.scan.WalkFindings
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

/** Albums in the catalog: how they are written, announced, kept and lost, against a real SQLite file. */
class CatalogDbAlbumsTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")
    private val pics = "C:\\Pics"

    private fun open(properties: Map<String, String> = emptyMap()) = CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers, properties).opened()

    private fun photo(name: String) = ImageAtLocation(location(name, pics), record())

    private suspend fun CatalogDb.put(vararg items: ImageAtLocation): List<PhotoId> =
        assertIs<SaveResult.Ok<List<PhotoId>>>(putImagesAt(pics, items.toList())).value

    private suspend fun CatalogDb.make(name: String, first: PhotoId? = null): Album =
        assertIs<SaveResult.Ok<Album>>(makeAlbum(name, name.lowercase(), setOfNotNull(first), 1)).value

    /** Puts the one photo of [place] in; whether that changed anything. */
    private suspend fun CatalogDb.putOne(place: AlbumPlace, atMillis: Long): SaveResult<Boolean> =
        when (val put = putInAlbum(place.album, setOf(place.photo), atMillis)) {
            is SaveResult.Ok -> SaveResult.Ok(put.value.added.isNotEmpty())
            SaveResult.DiskFull -> SaveResult.DiskFull
        }

    private suspend fun CatalogDb.takeOne(place: AlbumPlace): SaveResult<Boolean> = takeFromAlbum(place.album, setOf(place.photo))

    private suspend fun CatalogDb.albums(): Map<String, Set<PhotoId>> = loadLibrary().albums.associate { it.name to it.photos }

    /** Runs [write] and gives every change set announced by it. */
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
    fun `an album is made, announced once, and there after a restart`() = runBlocking<Unit> {
        open().use { catalog ->
            val change = catalog.changesOf { catalog.make("Holiday") }.single()
            assertEquals(listOf("Holiday" to emptySet<PhotoId>()), change.albumsAdded.map { it.name to it.photos })
        }
        open().use { assertEquals(mapOf("Holiday" to emptySet()), it.albums()) }
    }

    @Test
    fun `an album made with its first photo is one change set, holding both`() = runBlocking<Unit> {
        open().use { catalog ->
            val a = catalog.put(photo("a.jpg")).single()
            val change = catalog.changesOf { catalog.make("Pets", a) }.single()
            assertEquals(listOf(Album(AlbumId(1), "Pets", setOf(a))), change.albumsAdded)
            assertEquals(ChangeSet(albumsAdded = change.albumsAdded), change)
            assertEquals(mapOf("Pets" to setOf(a)), catalog.albums())
        }
    }

    @Test
    fun `a photo is put in any number of albums, once in each, and taken from one of them alone`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b) = catalog.put(photo("a.jpg"), photo("b.jpg"))
            val holiday = AlbumPlace(catalog.make("Holiday").id, a)
            val pets = AlbumPlace(catalog.make("Pets", b).id, a)
            val changes = catalog.changesOf {
                assertEquals(SaveResult.Ok(true), catalog.putOne(holiday, 2))
                assertEquals(SaveResult.Ok(false), catalog.putOne(holiday, 3), "already in it")
                assertEquals(SaveResult.Ok(true), catalog.putOne(pets, 4))
                assertEquals(SaveResult.Ok(true), catalog.takeOne(holiday))
                assertEquals(SaveResult.Ok(false), catalog.takeOne(holiday), "not in it any more")
            }
            assertEquals(
                listOf(ChangeSet(albumPlacesAdded = listOf(holiday)), ChangeSet(albumPlacesAdded = listOf(pets)), ChangeSet(albumPlacesRemoved = listOf(holiday))),
                changes,
            )
            assertEquals(mapOf("Holiday" to emptySet(), "Pets" to setOf(a, b)), catalog.albums())
        }
    }

    @Test
    fun `several photos are put in and taken out in one change each, telling those added from those in it already`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b, c, missing) = catalog.put(photo("a.jpg"), photo("b.jpg"), photo("c.jpg"), photo("d.jpg"))
            catalog.markMissing(DriveIdentity("drive-1"), WalkFindings(pics, setOf(pics), setOf(missing), emptyList()))
            val holiday = catalog.make("Holiday", a).id
            val changes = catalog.changesOf {
                assertEquals(SaveResult.Ok(PhotosPut(added = setOf(b, c), alreadyIn = setOf(a))), catalog.putInAlbum(holiday, setOf(a, b, c, missing), 2))
                assertEquals(SaveResult.Ok(PhotosPut(added = emptySet(), alreadyIn = setOf(a, b))), catalog.putInAlbum(holiday, setOf(a, b), 3))
                assertEquals(SaveResult.Ok(true), catalog.takeFromAlbum(holiday, setOf(b, c, missing)))
                assertEquals(SaveResult.Ok(false), catalog.takeFromAlbum(holiday, setOf(b, c)))
            }
            val places = listOf(b, c).map { AlbumPlace(holiday, it) }
            assertEquals(listOf(ChangeSet(albumPlacesAdded = places), ChangeSet(albumPlacesRemoved = places)), changes)
            assertEquals(mapOf("Holiday" to setOf(a)), catalog.albums())
        }
    }

    @Test
    fun `an album made with several photos is one change set, without those that are no photos any more`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b) = catalog.put(photo("a.jpg"), photo("b.jpg"))
            val change = catalog.changesOf {
                assertEquals(SaveResult.Ok(Album(AlbumId(1), "Pets", setOf(a, b))), catalog.makeAlbum("Pets", "pets", setOf(a, b, PhotoId(999)), 1))
            }.single()
            assertEquals(ChangeSet(albumsAdded = listOf(Album(AlbumId(1), "Pets", setOf(a, b)))), change)
        }
    }

    @Test
    fun `several photos that don't all fit on a full disk are none of them put in`() = runBlocking<Unit> {
        val first = open()
        val ids = first.put(*(1..3000).map { photo("$it.jpg") }.toTypedArray())
        val album = first.make("Holiday", ids[0]).id
        first.close()
        val pages = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("VACUUM")
                statement.executeQuery("PRAGMA page_count").use { it.next(); it.getLong(1) }
            }
        }
        open(mapOf("max_page_count" to pages.toString())).use { catalog ->
            assertEquals(SaveResult.DiskFull, catalog.putInAlbum(album, ids.toSet(), 1))
            assertEquals(mapOf("Holiday" to setOf(ids[0])), catalog.albums())
        }
    }

    @Test
    fun `only a present photo can be put in, and only in an album that is there`() = runBlocking<Unit> {
        open().use { catalog ->
            val (shown, missing, takenOut) = catalog.put(photo("a.jpg"), photo("b.jpg"), photo("c.jpg"))
            catalog.markMissing(DriveIdentity("drive-1"), WalkFindings(pics, setOf(pics), setOf(missing), emptyList()))
            catalog.chooseImages(listOf(takenOut), Verdict.PHOTO, Verdict.LEFT_OUT)
            val album = catalog.make("Holiday").id
            val places = listOf(missing, takenOut, PhotoId(999)).map { AlbumPlace(album, it) } + AlbumPlace(AlbumId(99), shown)
            assertEquals(emptyList(), catalog.changesOf { places.forEach { assertEquals(SaveResult.Ok(false), catalog.putOne(it, 1)) } })
            assertEquals(emptySet(), catalog.make("Pets", missing).photos, "the album is made all the same")
        }
    }

    @Test
    fun `a photo that goes missing or stops being a photo keeps its places, and one replaced loses them`() = runBlocking<Unit> {
        open().use { catalog ->
            val (missing, takenOut, replaced) = catalog.put(photo("a.jpg"), photo("b.jpg"), photo("c.jpg"))
            val album = catalog.make("Holiday").id
            for (id in listOf(missing, takenOut, replaced)) catalog.putOne(AlbumPlace(album, id), 1)
            catalog.markMissing(DriveIdentity("drive-1"), WalkFindings(pics, setOf(pics), setOf(missing), emptyList()))
            catalog.chooseImages(listOf(takenOut), Verdict.PHOTO, Verdict.LEFT_OUT)
            catalog.put(photo("c.jpg").copy(replacing = replaced))
            assertEquals(mapOf("Holiday" to setOf(missing, takenOut)), catalog.albums())
        }
    }

    @Test
    fun `a photo taken out can be put back, also when it has gone missing or stopped being a photo since, but not once it is replaced`() = runBlocking<Unit> {
        open().use { catalog ->
            val (shown, missing, notPhoto, replaced) = catalog.put(photo("a.jpg"), photo("b.jpg"), photo("c.jpg"), photo("d.jpg"))
            val album = catalog.make("Holiday").id
            val all = listOf(shown, missing, notPhoto, replaced).map { AlbumPlace(album, it) }
            for (place in all) {
                catalog.putOne(place, 1)
                catalog.takeOne(place)
            }
            catalog.markMissing(DriveIdentity("drive-1"), WalkFindings(pics, setOf(pics), setOf(missing), emptyList()))
            catalog.chooseImages(listOf(notPhoto), Verdict.PHOTO, Verdict.LEFT_OUT)
            catalog.put(photo("d.jpg").copy(replacing = replaced))
            val changes = catalog.changesOf {
                assertEquals(listOf(true, true, true, false).map { SaveResult.Ok(it) }, all.map { catalog.putBackInAlbum(it, 2) })
                assertEquals(SaveResult.Ok(false), catalog.putBackInAlbum(all[0], 3), "in it already")
                assertEquals(SaveResult.Ok(false), catalog.putBackInAlbum(AlbumPlace(AlbumId(99), shown), 3), "no such album")
            }
            assertEquals(all.take(3).map { ChangeSet(albumPlacesAdded = listOf(it)) }, changes)
            assertEquals(mapOf("Holiday" to setOf(shown, missing, notPhoto)), catalog.albums())
        }
    }

    @Test
    fun `an album is renamed, also to its own name in other capitals, keeps its photos, and still has the name after a restart`() = runBlocking<Unit> {
        open().use { catalog ->
            val a = catalog.put(photo("a.jpg")).single()
            val id = catalog.make("Holiday", a).id
            val changes = catalog.changesOf {
                assertEquals(SaveResult.Ok(true), catalog.renameAlbum(id, "HOLIDAY", "holiday"))
                assertEquals(SaveResult.Ok(true), catalog.renameAlbum(id, "Summer", "summer"))
                assertEquals(SaveResult.Ok(false), catalog.renameAlbum(AlbumId(99), "Winter", "winter"), "no such album")
            }
            assertEquals(listOf("HOLIDAY", "Summer").map { ChangeSet(albumsRenamed = mapOf(id to it)) }, changes)
            catalog.make("Holiday")
        }
        open().use { assertEquals(mapOf("Summer" to setOf(PhotoId(1)), "Holiday" to emptySet()), it.albums()) }
    }

    @Test
    fun `an album can't be given another album's name, and nothing changes`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.make("Holiday")
            val pets = catalog.make("Pets").id
            assertEquals(emptyList(), catalog.changesOf { assertThrows<SQLException> { runBlocking { catalog.renameAlbum(pets, "HOLIDAY", "holiday") } } })
            assertEquals(setOf("Holiday", "Pets"), catalog.albums().keys)
        }
    }

    @Test
    fun `deleting an album takes its places, also those not shown, and leaves the photos and the other albums`() = runBlocking<Unit> {
        open().use { catalog ->
            val (shown, missing) = catalog.put(photo("a.jpg"), photo("b.jpg"))
            val holiday = catalog.make("Holiday", shown).id
            catalog.putOne(AlbumPlace(holiday, missing), 1)
            catalog.make("Pets", shown)
            catalog.markMissing(DriveIdentity("drive-1"), WalkFindings(pics, setOf(pics), setOf(missing), emptyList()))
            val changes = catalog.changesOf {
                assertEquals(SaveResult.Ok(true), catalog.deleteAlbum(holiday))
                assertEquals(SaveResult.Ok(false), catalog.deleteAlbum(holiday), "it has gone already")
            }
            assertEquals(listOf(ChangeSet(albumsDeleted = listOf(holiday))), changes)
            assertEquals(mapOf("Pets" to setOf(shown)), catalog.albums())
            assertEquals(setOf(shown), catalog.loadLibrary().photos.map { it.id }.toSet())
            assertEquals(2, catalog.storedFilesIn(DriveIdentity("drive-1"), pics).size, "the missing photo's row stays too")
        }
        open().use { catalog ->
            assertEquals(setOf("Pets"), catalog.albums().keys)
            catalog.make("Holiday")
            assertEquals(emptySet(), catalog.albums().getValue("Holiday"), "a later album with the name is a new one")
        }
    }

    @Test
    fun `a second album with the same name is refused, and nothing changes`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.make("Holiday")
            assertEquals(emptyList(), catalog.changesOf { assertThrows<SQLException> { runBlocking { catalog.make("HOLIDAY") } } })
            assertEquals(setOf("Holiday"), catalog.albums().keys)
        }
    }

    @Test
    fun `a full disk changes nothing and announces nothing`() = runBlocking<Unit> {
        val first = open()
        val ids = first.put(*(1..1500).map { photo("$it.jpg") }.toTypedArray())
        val album = first.make("Holiday").id
        first.close()
        val pages = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("VACUUM")
                statement.executeQuery("PRAGMA page_count").use { it.next(); it.getLong(1) }
            }
        }
        open(mapOf("max_page_count" to pages.toString())).use { catalog ->
            // Small rows fill what is left of a page first: go on until one needs a new page.
            var added = 0
            while (added < ids.size && catalog.putOne(AlbumPlace(album, ids[added]), 1) == SaveResult.Ok(true)) added++
            check(added < ids.size) { "the disk never became full" }
            val before = catalog.albums()
            assertEquals(added, before.getValue("Holiday").size)
            // No announcement to wait for a last write with: on a full disk that write would be refused too.
            assertEquals(SaveResult.DiskFull, catalog.putOne(AlbumPlace(album, ids[added]), 1))
            assertEquals(SaveResult.DiskFull, catalog.putBackInAlbum(AlbumPlace(album, ids[added]), 1))
            assertEquals(SaveResult.DiskFull, catalog.makeAlbum("x".repeat(5000), "x", setOf(ids[added]), 1))
            assertEquals(SaveResult.DiskFull, catalog.renameAlbum(album, "x".repeat(5000), "x"))
            assertEquals(before, catalog.albums())
        }
    }

    @Test
    fun `an album whose deletion fails after its places have gone keeps them all, and nothing is announced`() = runBlocking<Unit> {
        open().use { catalog ->
            val photos = catalog.put(photo("a.jpg"), photo("b.jpg"))
            val album = catalog.make("Holiday", photos[0]).id
            catalog.putOne(AlbumPlace(album, photos[1]), 1)
        }
        // Fires only with the places already deleted, so the failure is truly part-way.
        DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use {
                it.execute(
                    """
                    CREATE TRIGGER refuse_deletion BEFORE DELETE ON album
                    WHEN NOT EXISTS (SELECT 1 FROM album_photo WHERE album_id = OLD.id)
                    BEGIN SELECT RAISE(ABORT, 'part-way'); END
                    """,
                )
            }
        }
        open().use { catalog ->
            val before = catalog.loadLibrary().albums
            assertEquals(2, before.single().photos.size)
            assertEquals(emptyList(), catalog.changesOf { assertThrows<SQLException> { runBlocking { catalog.deleteAlbum(before.single().id) } } })
            assertEquals(before, catalog.loadLibrary().albums)
        }
    }
}
