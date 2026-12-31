package photopher.data.catalog

import app.cash.sqldelight.EnumColumnAdapter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.withContext
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.album.PhotosPut
import photopher.core.concurrency.AppDispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import photopher.core.library.AppState
import photopher.core.library.ChangeMark
import photopher.core.library.ChangeSet
import photopher.core.library.FolderNode
import photopher.core.library.LibraryContents
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.IdentityDetails
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.photo.PixelSize
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.TrackedFolderId
import photopher.core.place.covers
import photopher.core.scan.SkippedItem
import photopher.core.scan.WalkFindings
import photopher.core.tracking.NewTrackedFolder
import photopher.core.tracking.StopPlan
import photopher.core.place.ImageLocation
import photopher.core.place.PathKey
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.AlbumWriter
import photopher.core.ports.CatalogIdentity
import photopher.core.ports.CatalogImage
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.ChangeMarks
import photopher.core.ports.ChoiceMade
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.ImageRecord
import photopher.core.ports.ImageCounts
import photopher.core.ports.LeftOutImage
import photopher.core.ports.StoredFile
import photopher.core.ports.SaveResult
import photopher.data.StoreOpenResult
import photopher.data.catalog.db.CatalogDatabase
import photopher.data.catalog.db.Image_file
import photopher.data.store.DevelopmentStoreFile
import photopher.data.store.IdentityRule
import photopher.data.store.SqliteFailures
import photopher.data.store.storeConnectionProperties
import java.nio.file.Files
import java.nio.file.Path
import java.sql.SQLException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** The result of SQLite's quick_check. */
sealed interface QuickCheckResult {
    /** The check found nothing wrong. */
    data object Ok : QuickCheckResult

    /** The check's own messages, or the error that stopped it. */
    data class Problems(val messages: List<String>) : QuickCheckResult
}

/**
 * Owns `catalog.db`. Writes run on the writer context (one at a time),
 * reads on the IO context, each on its own connection (the file is in WAL mode).
 */
class CatalogDb private constructor(
    private val driver: SqlDriver,
    private val database: CatalogDatabase,
    private val pathKeys: PathKeyPolicy,
    private val dispatchers: AppDispatchers,
    /** This file's catalog identity, recorded when it was created. */
    val identity: CatalogIdentity,
) : CatalogReader, CatalogWriter, AlbumWriter, ChangeMarks, AutoCloseable {

    private val queries = database.catalogQueries

    private val changeSets = MutableSharedFlow<ChangeSet>(replay = 0, extraBufferCapacity = CHANGE_BUFFER)

    override val changes: SharedFlow<ChangeSet> get() = changeSets

    /** What a transaction returns to its caller, and the change set to announce once it has committed. */
    private class Written<T>(val value: T, val change: ChangeSet?)

    override suspend fun putImagesAt(chainFrom: String, items: List<ImageAtLocation>): SaveResult<List<PhotoId>> {
        val fromKey = pathKeys.keyOf(chainFrom)
        val separator = PathText.separatorOf(chainFrom)
        items.forEach {
            // A programming error, found before anything is written.
            require(fromKey.covers(pathKeys.keyOf(it.location.folderPath), separator)) {
                "The folder ${it.location.folderPath} is not inside $chainFrom"
            }
        }
        if (items.isEmpty()) return SaveResult.Ok(emptyList())
        return write {
            val chains = FolderChains(queries, pathKeys)
            val added = mutableListOf<PhotoSummary>()
            val changed = mutableListOf<PhotoSummary>()
            val returned = mutableListOf<PhotoSummary>()
            val replaced = mutableListOf<PhotoId>()
            val leftOut = mutableListOf<PhotoId>()
            val notPhotos = mutableListOf<PhotoId>()
            val ids = items.map { item ->
                queries.insertDriveIfAbsent(item.location.drive.value, null)
                val driveId = queries.driveIdByIdentity(item.location.drive.value).executeAsOne()
                val folderId = chains.ensure(item.location.drive, driveId, chainFrom, item.location.folderPath)
                val nameKey = pathKeys.keyOf(item.location.fileName)
                // A different file at a known place: the old row goes first, so the new one is a fresh insert.
                item.replacing?.let {
                    queries.deleteImage(it.value)
                    replaced += it
                }
                val before = queries.imagePresenceAt(folderId, nameKey.value).executeAsOneOrNull()
                val id = upsert(folderId, nameKey, item.location, item.record)
                val details = item.record.details
                val summary = PhotoSummary(
                    PhotoId(id), FolderId(folderId), item.location.fileName, nameKey, details.takenAt?.truncatedTo(ChronoUnit.SECONDS), details.camera,
                )
                val verdict = effectiveVerdict(before?.user_verdict, item.record.autoVerdict)
                when {
                    verdict == Verdict.LEFT_OUT -> leftOut += summary.id
                    // The user said it is no photo, so the snapshot doesn't hold it; only that it is back is news, for the list of images left out.
                    verdict == Verdict.NOT_PHOTO -> if (before?.presence == Presence.MISSING) notPhotos += summary.id
                    before == null -> added += summary
                    before.presence == Presence.MISSING -> returned += summary
                    else -> changed += summary
                }
                PhotoId(id)
            }
            Written(
                ids,
                ChangeSet(
                    photosAdded = added, photosChanged = changed, photosReturned = returned, photosReplaced = replaced,
                    imagesLeftOut = leftOut, imagesNotPhotos = notPhotos, foldersPut = chains.foldersPut(),
                ),
            )
        }
    }

    override suspend fun markMissing(drive: DriveIdentity, findings: WalkFindings): SaveResult<List<PhotoId>> = write {
        val driveId = queries.driveIdByIdentity(drive.value).executeAsOneOrNull() ?: return@write Written(emptyList(), null)
        val separator = PathText.separatorOf(findings.root)
        val rootKey = pathKeys.keyOf(findings.root)
        val keep = findings.keep.map { pathKeys.keyOf(it) }
        val listed = findings.listedFolders.mapTo(HashSet()) { pathKeys.keyOf(it) }
        // The folders whose rows this walk answers for: under the root, and under no place it was told to keep.
        val answerable = queries.foldersOnDrive(driveId).executeAsList()
            .filter { folder ->
                val key = PathKey(folder.path_key)
                rootKey.covers(key, separator) && keep.none { it.covers(key, separator) }
            }
            .associate { it.id to PathKey(it.path_key) }
        val made = LinkedHashSet<PhotoId>()
        answerable.filterValues { it !in listed }.keys.forEach { folderId ->
            queries.presentImagesIn(folderId).executeAsList().forEach { made += PhotoId(it) }
        }
        findings.notFound.forEach { id ->
            val folderId = queries.presentImageFolder(id.value).executeAsOneOrNull()
            if (folderId != null && folderId in answerable) made += id
        }
        made.forEach { queries.markImageMissing(it.value) }
        Written(made.toList(), if (made.isEmpty()) null else ChangeSet(photosMadeMissing = made.toList()))
    }

    override suspend fun markFoundGone(id: PhotoId): SaveResult<Boolean> = write {
        val present = queries.presentImageFolder(id.value).executeAsOneOrNull() != null
        if (present) queries.markImageMissing(id.value)
        Written(present, if (present) ChangeSet(photosFoundGone = listOf(id)) else null)
    }

    override suspend fun addTrackedFolders(
        folders: List<NewTrackedFolder>,
        completingWelcome: Boolean,
        reachedByOuterChanges: Map<TrackedFolderId, Boolean>,
    ): SaveResult<List<TrackedFolderId>> = write {
        val changed = applyReachedByOuter(reachedByOuterChanges)
        val added = folders.map { folder ->
            queries.upsertDrive(folder.drive.identity.value, folder.drive.label)
            val driveId = queries.driveIdByIdentity(folder.drive.identity.value).executeAsOne()
            val key = pathKeys.keyOf(folder.path)
            queries.insertTrackedFolder(
                driveId, folder.path, key.value, folder.name, folder.nameKey,
                if (folder.reachedByOuter) 1 else 0, folder.addedAtMillis,
            )
            val id = TrackedFolderId(queries.trackedFolderIdAt(driveId, key.value).executeAsOne())
            TrackedFolder(id, folder.drive.identity, folder.path, key, folder.name, folder.reachedByOuter)
        }
        if (completingWelcome) queries.completeWelcome()
        Written(
            added.map { it.id },
            ChangeSet(
                trackedFoldersAdded = added,
                trackedFoldersChanged = changed,
                appState = if (completingWelcome) AppState(true, false) else null,
            ),
        )
    }

    override suspend fun setReachedByOuter(changes: Map<TrackedFolderId, Boolean>): SaveResult<Unit> = write {
        val changed = applyReachedByOuter(changes)
        Written(Unit, if (changed.isEmpty()) null else ChangeSet(trackedFoldersChanged = changed))
    }

    override suspend fun renameTrackedFolder(id: TrackedFolderId, name: String, nameKey: String): SaveResult<Boolean> = write {
        val renamed = readTrackedFolders().find { it.id == id }?.copy(name = name)
        if (renamed != null) queries.renameTrackedFolder(name, nameKey, id.value)
        Written(renamed != null, renamed?.let { ChangeSet(trackedFoldersChanged = listOf(it)) })
    }

    override suspend fun forgetTrackedFolder(id: TrackedFolderId): SaveResult<Boolean> = write {
        val tracked = readTrackedFolders()
        val plan = StopPlan.of(id, tracked) ?: return@write Written(false, null)
        val drive = plan.stopped.drive
        val driveId = queries.driveIdByIdentity(drive.value).executeAsOne()
        val flagsChanged = applyReachedByOuter(plan.flagChanges)
        val rows = queries.folderLinksOnDrive(driveId).executeAsList()
        val going = rows.filter { plan.forgets(PathKey(it.path_key)) }.mapTo(LinkedHashSet()) { it.id }
        val images = going.flatMap { queries.imagesIn(it).executeAsList() }.map(::PhotoId)
        // Their album places go with them (the schema's cascade).
        going.forEach { queries.deleteImagesIn(it) }
        // Links first, those among the rows that go too: a row that another still hangs under can't be deleted.
        val hanging = rows.filter { it.parent_id in going }
        hanging.forEach { queries.setFolderParent(null, it.id) }
        going.forEach { queries.deleteFolder(it) }
        val skipped = queries.skippedItemKeysOn(driveId).executeAsList().filter { plan.forgets(PathKey(it.path_key)) }
        skipped.forEach { queries.deleteSkippedItem(it.id) }
        queries.deleteTrackedFolder(id.value)
        queries.deleteDriveIfUnused(driveId)
        Written(
            true,
            ChangeSet(
                photosRemoved = images,
                foldersPut = hanging.filter { it.id !in going }.map { FolderNode(FolderId(it.id), drive, it.path, PathKey(it.path_key), parent = null) },
                foldersRemoved = going.map(::FolderId),
                trackedFoldersChanged = flagsChanged,
                trackedFoldersRemoved = listOf(id),
                skippedItemsReplaced = skipped.isNotEmpty(),
            ),
        )
    }

    override suspend fun linkInnerFolders(drive: DriveIdentity, outer: String, inners: List<String>): SaveResult<Unit> = write {
        val driveId = queries.driveIdByIdentity(drive.value).executeAsOneOrNull() ?: return@write Written(Unit, null)
        val chains = FolderChains(queries, pathKeys)
        for (inner in inners) chains.ensure(drive, driveId, outer, inner)
        val put = chains.foldersPut()
        Written(Unit, if (put.isEmpty()) null else ChangeSet(foldersPut = put))
    }

    /** Inside the caller's transaction: sets the flags in [changes] that differ; gives those folders as they now are. */
    private fun applyReachedByOuter(changes: Map<TrackedFolderId, Boolean>): List<TrackedFolder> {
        if (changes.isEmpty()) return emptyList()
        return readTrackedFolders()
            .filter { folder -> changes[folder.id]?.let { it != folder.reachedByOuter } == true }
            .map { folder ->
                val reached = changes.getValue(folder.id)
                queries.setReachedByOuter(if (reached) 1 else 0, folder.id.value)
                folder.copy(reachedByOuter = reached)
            }
    }

    override suspend fun chooseImages(ids: List<PhotoId>, from: Verdict, choice: Verdict): SaveResult<List<ChoiceMade>> = write {
        val made = mutableListOf<ChoiceMade>()
        val change = changeChoices(ids) { id, before, verdict ->
            if (verdict != from) return@changeChoices null
            made += ChoiceMade(id, before, choice)
            NewChoice(choice)
        }
        Written(made, change)
    }

    override suspend fun undoChoices(choices: List<ChoiceMade>): SaveResult<Boolean> = write {
        val made = choices.associateBy { it.id }
        val change = changeChoices(choices.map { it.id }) { id, now, _ -> made.getValue(id).takeIf { it.now == now }?.let { NewChoice(it.before) } }
        Written(change != null, change)
    }

    /** The choice an image is given; null is none. */
    private class NewChoice(val choice: Verdict?)

    /**
     * Inside the caller's transaction: asks [decide] about each present image of [ids], from its present choice and
     * what it counts as, and stores the choice it gives (null: leave the image alone). Gives the change set saying
     * what the images changed now are; null when none was.
     */
    private fun changeChoices(ids: List<PhotoId>, decide: (id: PhotoId, choice: Verdict?, verdict: Verdict) -> NewChoice?): ChangeSet? {
        val photos = mutableListOf<PhotoSummary>()
        val leftOut = mutableListOf<PhotoId>()
        val notPhotos = mutableListOf<PhotoId>()
        for (id in ids) {
            val row = queries.presentImageForChoice(id.value).executeAsOneOrNull() ?: continue
            val new = decide(id, row.user_verdict, effectiveVerdict(row.user_verdict, row.auto_verdict)) ?: continue
            queries.setUserVerdict(new.choice, id.value)
            when (effectiveVerdict(new.choice, row.auto_verdict)) {
                Verdict.PHOTO -> photos += PhotoSummary(
                    id, FolderId(row.folder_id), row.name, PathKey(row.name_key), row.taken_at?.let(::parseTakenAt), Camera(row.camera_make, row.camera_model),
                )
                Verdict.LEFT_OUT -> leftOut += id
                Verdict.NOT_PHOTO -> notPhotos += id
            }
        }
        if (photos.isEmpty() && leftOut.isEmpty() && notPhotos.isEmpty()) return null
        return ChangeSet(photosAdded = photos, imagesLeftOut = leftOut, imagesNotPhotos = notPhotos)
    }

    override suspend fun makeAlbum(name: String, nameKey: String, photos: Set<PhotoId>, atMillis: Long): SaveResult<Album> = write {
        queries.insertAlbum(name, nameKey, atMillis)
        val id = AlbumId(queries.albumIdByKey(nameKey).executeAsOne())
        val album = Album(id, name, photos.filterTo(LinkedHashSet()) { insertPlace(AlbumPlace(id, it), atMillis) })
        Written(album, ChangeSet(albumsAdded = listOf(album)))
    }

    override suspend fun putInAlbum(album: AlbumId, photos: Set<PhotoId>, atMillis: Long): SaveResult<PhotosPut> = write {
        val (alreadyIn, others) = photos.partition { holds(AlbumPlace(album, it)) }
        val added = if (albumExists(album)) others.map { AlbumPlace(album, it) }.filter { insertPlace(it, atMillis) } else emptyList()
        Written(
            PhotosPut(added.mapTo(LinkedHashSet()) { it.photo }, alreadyIn.toSet()),
            if (added.isNotEmpty()) ChangeSet(albumPlacesAdded = added) else null,
        )
    }

    override suspend fun takeFromAlbum(album: AlbumId, photos: Set<PhotoId>): SaveResult<Boolean> = write {
        val held = photos.map { AlbumPlace(album, it) }.filter(::holds)
        held.forEach { queries.deleteAlbumPhoto(it.album.value, it.photo.value) }
        Written(held.isNotEmpty(), if (held.isNotEmpty()) ChangeSet(albumPlacesRemoved = held) else null)
    }

    override suspend fun putBackInAlbum(place: AlbumPlace, atMillis: Long): SaveResult<Boolean> = write {
        val back = albumExists(place.album) && queries.imageExists(place.photo.value).executeAsOne() > 0 && !holds(place)
        if (back) queries.insertAlbumPhoto(place.album.value, place.photo.value, atMillis)
        Written(back, if (back) ChangeSet(albumPlacesAdded = listOf(place)) else null)
    }

    override suspend fun renameAlbum(id: AlbumId, name: String, nameKey: String): SaveResult<Boolean> = write {
        val known = albumExists(id)
        if (known) queries.renameAlbum(name, nameKey, id.value)
        Written(known, if (known) ChangeSet(albumsRenamed = mapOf(id to name)) else null)
    }

    override suspend fun deleteAlbum(id: AlbumId): SaveResult<Boolean> = write {
        val known = albumExists(id)
        if (known) {
            // The places first: they refer to the album, and nothing deletes them with it.
            queries.deleteAlbumPhotosOf(id.value)
            queries.deleteAlbum(id.value)
        }
        Written(known, if (known) ChangeSet(albumsDeleted = listOf(id)) else null)
    }

    private fun albumExists(id: AlbumId): Boolean = queries.albumExists(id.value).executeAsOne() > 0

    /** Inside the caller's transaction: puts [place]'s photo in its album; false when it is no present photo, or is in it already. */
    private fun insertPlace(place: AlbumPlace, atMillis: Long): Boolean {
        val image = queries.presentImageForChoice(place.photo.value).executeAsOneOrNull() ?: return false
        if (effectiveVerdict(image.user_verdict, image.auto_verdict) != Verdict.PHOTO || holds(place)) return false
        queries.insertAlbumPhoto(place.album.value, place.photo.value, atMillis)
        return true
    }

    private fun holds(place: AlbumPlace): Boolean = queries.albumHolds(place.album.value, place.photo.value).executeAsOne() > 0

    private fun readAlbums(): List<Album> {
        val photos = queries.allAlbumPhotos().executeAsList().groupBy({ it.album_id }, { PhotoId(it.image_id) })
        return queries.allAlbums().executeAsList().map { Album(AlbumId(it.id), it.name, photos[it.id].orEmpty().toSet()) }
    }

    override suspend fun completeWelcome(): SaveResult<Unit> = write {
        queries.completeWelcome()
        Written(Unit, ChangeSet(appState = AppState(welcomeCompleted = true, startedAgain = false)))
    }

    override suspend fun replaceSkippedItems(
        drive: DriveIdentity,
        under: String,
        except: List<String>,
        items: List<SkippedItem>,
        foundAtMillis: Long,
    ): SaveResult<Unit> = write {
        queries.insertDriveIfAbsent(drive.value, null)
        val driveId = queries.driveIdByIdentity(drive.value).executeAsOne()
        val separator = PathText.separatorOf(under)
        val underKey = pathKeys.keyOf(under)
        val exceptKeys = except.map { pathKeys.keyOf(it) }
        queries.skippedItemKeysOn(driveId).executeAsList()
            .filter { row ->
                val key = PathKey(row.path_key)
                underKey.covers(key, separator) && exceptKeys.none { it.covers(key, separator) }
            }
            .forEach { queries.deleteSkippedItem(it.id) }
        items.forEach {
            queries.insertSkippedItem(driveId, it.path, pathKeys.keyOf(it.path).value, it.kind.name, it.reason.name, foundAtMillis)
        }
        Written(Unit, ChangeSet(skippedItemsReplaced = true))
    }

    /**
     * Runs [body] in one transaction on the writer context, then announces its change set. When the disk
     * is full SQLite rolls the transaction back by itself, so SQLDelight's own rollback then fails with an
     * unrelated "no transaction is active" error that hides the real cause. The first failure inside the
     * transaction is kept here to tell them apart.
     *
     * The announcement is made on the writer context straight after the commit. A collector that falls
     * behind suspends this call, not the writer thread, so another call can commit meanwhile; commits and
     * announcements still happen in the same order, because the writer runs one thing at a time and
     * suspended announcers are resumed first in, first out.
     */
    private suspend fun <T> write(body: () -> Written<T>): SaveResult<T> = withContext(dispatchers.writer) {
        var firstFailure: SQLException? = null
        val written = try {
            database.transactionWithResult<Written<T>> {
                try {
                    body()
                } catch (e: SQLException) {
                    firstFailure = e
                    throw e
                }
            }
        } catch (e: SQLException) {
            // The transaction has rolled back, so nothing was changed.
            val cause = firstFailure ?: e
            if (SqliteFailures.isDiskFull(cause)) return@withContext SaveResult.DiskFull else throw cause
        }
        written.change?.let { changeSets.emit(it) }
        SaveResult.Ok(written.value)
    }

    override suspend fun announce(mark: ChangeMark) = withContext(dispatchers.writer) { changeSets.emit(ChangeSet(mark = mark)) }

    /** Inserts or updates one image row inside the caller's transaction; returns its ID. */
    private fun upsert(folderId: Long, nameKey: PathKey, location: ImageLocation, record: ImageRecord): Long {
        val details = record.details
        queries.upsertImage(
            folder_id = folderId,
            name = location.fileName,
            name_key = nameKey.value,
            size_bytes = record.fingerprint.sizeBytes,
            modified_at = record.fingerprint.modifiedAtMillis,
            format = record.format,
            auto_verdict = record.autoVerdict,
            taken_at = details.takenAt?.truncatedTo(ChronoUnit.SECONDS)?.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            camera_make = details.camera.make,
            camera_model = details.camera.model,
            width = details.pixelSize?.width?.toLong(),
            height = details.pixelSize?.height?.toLong(),
            orientation = details.orientation.exifCode.toLong(),
            details_version = record.detailsVersion.toLong(),
        )
        return queries.imageIdAt(folderId, nameKey.value).executeAsOne()
    }

    override suspend fun loadLibrary(): LibraryContents = withContext(dispatchers.io) {
        // A library has few cameras and many photos: photos of one camera share one value, which saves memory.
        val cameras = HashMap<Camera, Camera>()
        LibraryContents(
            photos = queries.libraryPhotos().executeAsList().map {
                PhotoSummary(
                    PhotoId(it.id), FolderId(it.folder_id), it.name, PathKey(it.name_key),
                    it.taken_at?.let(::parseTakenAt),
                    Camera(it.camera_make, it.camera_model).let { camera -> cameras.getOrPut(camera) { camera } },
                )
            },
            folders = queries.libraryFolders().executeAsList().map {
                FolderNode(FolderId(it.id), DriveIdentity(it.drive_identity), it.path, PathKey(it.path_key), it.parent_id?.let { id -> FolderId(id) })
            },
            trackedFolders = readTrackedFolders(),
            leftOut = queries.leftOutIds().executeAsList().mapTo(HashSet()) { PhotoId(it) },
            albums = readAlbums(),
        )
    }

    override suspend fun leftOutImages(also: Set<PhotoId>): List<LeftOutImage> = withContext(dispatchers.io) {
        fun listed(id: Long, folder: Long, name: String, folderPath: String, drive: String) =
            LeftOutImage(PhotoId(id), FolderId(folder), ImageLocation(DriveIdentity(drive), folderPath, name))
        val waiting = queries.leftOutImages(::listed).executeAsList()
        val rest = also - waiting.mapTo(HashSet()) { it.id }
        // Chunks keep each query under SQLite's limit on the number of variables.
        waiting + rest.chunked(ID_CHUNK).flatMap { ids -> queries.listedImagesById(ids.map { it.value }, ::listed).executeAsList() }
    }

    /** What an image counts as: the user's choice, or the app's verdict when there is none. */
    private fun effectiveVerdict(user: Verdict?, auto: Verdict): Verdict = user ?: auto

    override suspend fun trackedFolders(): List<TrackedFolder> = withContext(dispatchers.io) { readTrackedFolders() }

    override suspend fun imageCountsUnder(drive: DriveIdentity, root: String, except: List<String>): ImageCounts = withContext(dispatchers.io) {
        val counts = foldersUnder(drive, root, except).map { queries.presentImageCountsIn(it).executeAsOne() }
        ImageCounts(counts.sumOf { it.photos }.toInt(), counts.sumOf { it.left_out }.toInt())
    }

    override suspend fun anyChoiceUnder(drive: DriveIdentity, root: String, except: List<String>): Boolean = withContext(dispatchers.io) {
        foldersUnder(drive, root, except).any { queries.presentChoicesIn(it).executeAsOne() > 0 }
    }

    /** The IDs of the folder rows on [drive] covered by [root] and by none of [except]. */
    private fun foldersUnder(drive: DriveIdentity, root: String, except: List<String>): List<Long> {
        val driveId = queries.driveIdByIdentity(drive.value).executeAsOneOrNull() ?: return emptyList()
        val separator = PathText.separatorOf(root)
        val rootKey = pathKeys.keyOf(root)
        val exceptKeys = except.map { pathKeys.keyOf(it) }
        return queries.foldersOnDrive(driveId).executeAsList()
            .filter { folder ->
                val key = PathKey(folder.path_key)
                rootKey.covers(key, separator) && exceptKeys.none { it.covers(key, separator) }
            }
            .map { it.id }
    }

    private fun readTrackedFolders(): List<TrackedFolder> = queries.allTrackedFolders().executeAsList().map {
        TrackedFolder(
            TrackedFolderId(it.id), DriveIdentity(it.drive_identity), it.path, PathKey(it.path_key),
            it.name.orEmpty(), it.reached_by_outer == 1L,
        )
    }

    override suspend fun appState(): AppState = withContext(dispatchers.io) {
        queries.appState().executeAsOneOrNull()?.let { AppState(it.welcome_completed == 1L, it.started_again == 1L) }
            ?: AppState(welcomeCompleted = false, startedAgain = false)
    }

    override suspend fun storedFilesIn(drive: DriveIdentity, folderPath: String): List<StoredFile> =
        withContext(dispatchers.io) {
            queries.storedFilesIn(drive.value, pathKeys.keyOf(folderPath).value).executeAsList().map {
                StoredFile(
                    PhotoId(it.id), PathKey(it.name_key), Fingerprint(it.size_bytes, it.modified_at), it.presence,
                    IdentityDetails(it.taken_at?.let(::parseTakenAt), it.camera_make, it.camera_model),
                    effectiveVerdict(it.user_verdict, it.auto_verdict), it.user_verdict,
                )
            }
        }

    /**
     * `PRAGMA quick_check` on the IO context, outside any transaction. Never throws for damage: a
     * failing check is [QuickCheckResult.Problems] with the error's message.
     */
    suspend fun quickCheck(): QuickCheckResult = withContext(dispatchers.io) {
        try {
            val messages = driver.executeQuery(
                null,
                "PRAGMA quick_check",
                { cursor ->
                    val rows = mutableListOf<String>()
                    while (cursor.next().value) cursor.getString(0)?.let { rows += it }
                    QueryResult.Value(rows)
                },
                0,
            ).value
            if (messages == listOf("ok")) QuickCheckResult.Ok else QuickCheckResult.Problems(messages)
        } catch (e: SQLException) {
            QuickCheckResult.Problems(listOf(e.message ?: e::class.java.simpleName))
        }
    }

    /**
     * `VACUUM INTO` [to] on the IO context, outside any transaction: a compacted copy of the catalog.
     * [to] must not exist (`IllegalArgumentException`). When the disk is full no file is left at [to].
     */
    suspend fun compactCopy(to: Path): SaveResult<Unit> = withContext(dispatchers.io) {
        require(!Files.exists(to)) { "The compact copy's target already exists: $to" }
        try {
            driver.execute(null, "VACUUM INTO ?", 1) { bindString(0, to.toString()) }.value
            SaveResult.Ok(Unit)
        } catch (e: SQLException) {
            Files.deleteIfExists(to)
            if (SqliteFailures.isDiskFull(e)) SaveResult.DiskFull else throw e
        }
    }

    override suspend fun image(id: PhotoId): CatalogImage? = withContext(dispatchers.io) {
        queries.imageById(id.value).executeAsOneOrNull()?.let { row ->
            CatalogImage(
                id = PhotoId(row.id),
                location = ImageLocation(DriveIdentity(row.drive_identity), row.folder_path, row.name),
                presence = row.presence,
                record = ImageRecord(
                    format = row.format,
                    fingerprint = Fingerprint(row.size_bytes, row.modified_at),
                    details = PhotoDetails(
                        takenAt = row.taken_at?.let(::parseTakenAt),
                        camera = Camera(row.camera_make, row.camera_model),
                        orientation = Orientation.fromExifCode(row.orientation.toInt()),
                        pixelSize = if (row.width != null && row.height != null) PixelSize(row.width.toInt(), row.height.toInt()) else null,
                    ),
                    detailsVersion = row.details_version.toInt(),
                    autoVerdict = row.auto_verdict,
                ),
                choice = row.user_verdict,
            )
        }
    }

    /** Closes the database's connections. */
    override fun close() = driver.close()

    /** A stored date taken, written as an ISO local date-time. */
    private fun parseTakenAt(text: String): LocalDateTime = LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME)

    companion object {
        private const val CHANGE_BUFFER = 64
        private const val ID_CHUNK = 500

        /**
         * The development generation of `catalog.db`. Before the first release, raise it whenever the schema changes, or
         * when what is stored must be judged again although no table changed (unchanged files are never opened again, so
         * their rows would keep the old verdicts).
         */
        const val GENERATION: Long = 5

        /** Blocking. A new or replaced file gets a new random identity. */
        fun open(
            file: Path,
            pathKeys: PathKeyPolicy,
            dispatchers: AppDispatchers,
            extraConnectionProperties: Map<String, String> = emptyMap(),
        ): StoreOpenResult<CatalogDb> =
            when (
                val result = DevelopmentStoreFile(
                    file, GENERATION, IdentityRule.OwnNewIdentity, CatalogDatabase.Schema,
                    storeConnectionProperties(extraConnectionProperties),
                ).open()
            ) {
                is StoreOpenResult.Opened -> {
                    val database = CatalogDatabase(
                        result.store.driver,
                        Image_file.Adapter(
                            presenceAdapter = EnumColumnAdapter(),
                            formatAdapter = EnumColumnAdapter(),
                            auto_verdictAdapter = EnumColumnAdapter(),
                            user_verdictAdapter = EnumColumnAdapter(),
                        ),
                    )
                    StoreOpenResult.Opened(
                        CatalogDb(result.store.driver, database, pathKeys, dispatchers, result.store.catalogIdentity),
                        result.replacement,
                    )
                }
                is StoreOpenResult.Damaged -> result
                is StoreOpenResult.Failed -> result
            }
    }
}
