package photopher.data.catalog

import app.cash.sqldelight.EnumColumnAdapter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.withContext
import photopher.core.concurrency.AppDispatchers
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.photo.PixelSize
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.place.PathKey
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.CatalogIdentity
import photopher.core.ports.CatalogImage
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.ImageRecord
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
) : CatalogReader, CatalogWriter, AutoCloseable {

    private val queries = database.catalogQueries

    override suspend fun putImageAt(location: ImageLocation, record: ImageRecord): SaveResult<PhotoId> =
        writeInTransaction { PhotoId(upsert(location, record)) }

    override suspend fun putImagesAt(items: List<ImageAtLocation>): SaveResult<List<PhotoId>> =
        writeInTransaction { items.map { PhotoId(upsert(it.location, it.record)) } }

    /**
     * Runs [body] in one transaction on the writer context. When the disk is full SQLite rolls the
     * transaction back by itself, so SQLDelight's own rollback then fails with an unrelated "no
     * transaction is active" error that hides the real cause. The first failure inside the
     * transaction is kept here to tell them apart.
     */
    private suspend fun <T> writeInTransaction(body: () -> T): SaveResult<T> = withContext(dispatchers.writer) {
        var firstFailure: SQLException? = null
        try {
            val value = database.transactionWithResult {
                try {
                    body()
                } catch (e: SQLException) {
                    firstFailure = e
                    throw e
                }
            }
            SaveResult.Ok(value)
        } catch (e: SQLException) {
            // The transaction has rolled back, so nothing was changed.
            val cause = firstFailure ?: e
            if (SqliteFailures.isDiskFull(cause)) SaveResult.DiskFull else throw cause
        }
    }

    /** Inserts or updates one row (and its drive and folder rows) inside the caller's transaction; returns its ID. */
    private fun upsert(location: ImageLocation, record: ImageRecord): Long {
        queries.insertDriveIfAbsent(location.drive.value, null)
        val driveId = queries.driveIdByIdentity(location.drive.value).executeAsOne()
        val folderKey = pathKeys.keyOf(location.folderPath).value
        queries.insertFolderIfAbsent(driveId, location.folderPath, folderKey, null)
        val folderId = queries.folderIdAt(driveId, folderKey).executeAsOne()
        val nameKey = pathKeys.keyOf(location.fileName).value
        val details = record.details
        queries.upsertImage(
            folder_id = folderId,
            name = location.fileName,
            name_key = nameKey,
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
        return queries.imageIdAt(folderId, nameKey).executeAsOne()
    }

    override suspend fun storedFilesIn(drive: DriveIdentity, folderPath: String): List<StoredFile> =
        withContext(dispatchers.io) {
            queries.storedFilesIn(drive.value, pathKeys.keyOf(folderPath).value).executeAsList().map {
                StoredFile(PhotoId(it.id), PathKey(it.name_key), Fingerprint(it.size_bytes, it.modified_at))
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
                        takenAt = row.taken_at?.let { LocalDateTime.parse(it, DateTimeFormatter.ISO_LOCAL_DATE_TIME) },
                        camera = Camera(row.camera_make, row.camera_model),
                        orientation = Orientation.fromExifCode(row.orientation.toInt()),
                        pixelSize = if (row.width != null && row.height != null) PixelSize(row.width.toInt(), row.height.toInt()) else null,
                    ),
                    detailsVersion = row.details_version.toInt(),
                    autoVerdict = row.auto_verdict,
                ),
            )
        }
    }

    /** Closes the database's connections. */
    override fun close() = driver.close()

    companion object {
        /** The development generation of `catalog.db`: raise it whenever the schema changes before the first release. */
        const val GENERATION: Long = 1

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
