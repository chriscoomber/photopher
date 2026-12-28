package photopher.data.previews

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext
import photopher.core.concurrency.AppDispatchers
import photopher.core.library.ChangeSet
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.core.ports.CatalogIdentity
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.ThumbnailStore
import photopher.data.StoreOpenResult
import photopher.data.previews.db.PreviewDatabase
import photopher.data.store.DevelopmentStoreFile
import photopher.data.store.IdentityRule
import photopher.data.store.SqliteFailures
import photopher.data.store.storeConnectionProperties
import java.nio.file.Path
import java.sql.SQLException

/**
 * Owns `previews.db`. Writes run on the writer context, reads on the IO
 * context, as in the catalog. Once [followCatalog] has started it, the previews of photos that leave the
 * library (made missing, replaced, removed or left out) are deleted as the catalog announces them.
 */
class ThumbStore private constructor(
    private val driver: SqlDriver,
    private val database: PreviewDatabase,
    private val dispatchers: AppDispatchers,
) : ThumbnailStore, AutoCloseable {

    private val queries = database.previewQueries
    private val storedFlow = MutableSharedFlow<Set<PhotoId>>(replay = 0, extraBufferCapacity = STORED_BUFFER)

    override val stored: SharedFlow<Set<PhotoId>> get() = storedFlow

    override suspend fun put(preview: StoredPreview): SaveResult<Unit> = withContext(dispatchers.writer) {
        try {
            queries.upsertPreview(
                preview.photoId.value,
                preview.locationKey.value,
                preview.fingerprint.sizeBytes,
                preview.fingerprint.modifiedAtMillis,
                preview.jpeg,
            )
        } catch (e: SQLException) {
            return@withContext if (SqliteFailures.isDiskFull(e)) SaveResult.DiskFull else throw e
        }
        // After the commit; a collector that falls behind holds up this call, not the writer thread.
        storedFlow.emit(setOf(preview.photoId))
        SaveResult.Ok(Unit)
    }

    override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> = withContext(dispatchers.writer) {
        // When the disk is full SQLite rolls the transaction back by itself, so SQLDelight's own rollback
        // then fails with an unrelated "no transaction is active" error. Keep the first failure to tell them apart.
        var firstFailure: SQLException? = null
        try {
            database.transaction {
                try {
                    previews.forEach {
                        queries.upsertPreview(it.photoId.value, it.locationKey.value, it.fingerprint.sizeBytes, it.fingerprint.modifiedAtMillis, it.jpeg)
                    }
                } catch (e: SQLException) {
                    firstFailure = e
                    throw e
                }
            }
        } catch (e: SQLException) {
            val cause = firstFailure ?: e
            return@withContext if (SqliteFailures.isDiskFull(cause)) SaveResult.DiskFull else throw cause
        }
        storedFlow.emit(previews.mapTo(HashSet()) { it.photoId })
        SaveResult.Ok(Unit)
    }

    /**
     * Subscribes to the catalog's [changes] and returns once subscribed, so a change set announced after this
     * returns is never missed; collecting goes on in [scope] until it is cancelled. For each change set naming
     * photos that leave the library, their previews are deleted in one transaction of this store's own, on the
     * writer context, after the change set was received (the catalog's writer is never held up by it). A deletion
     * that finds the disk full, or fails, is reported on [reportProblem] and the following goes on: a preview left
     * behind is only an unused row, and the next check's comparison never trusts a preview of a missing row.
     */
    suspend fun followCatalog(
        changes: SharedFlow<ChangeSet>,
        scope: CoroutineScope,
        reportProblem: (String) -> Unit = { System.err.println(it) },
    ) {
        val subscribed = CompletableDeferred<Unit>()
        scope.launch {
            changes.onSubscription { subscribed.complete(Unit) }.collect { change ->
                val gone = change.previewsGone
                if (gone.isEmpty()) return@collect
                try {
                    if (delete(gone) == SaveResult.DiskFull) reportProblem("previews of ${gone.size} photos not deleted: the disk is full")
                } catch (e: SQLException) {
                    reportProblem("previews of ${gone.size} photos not deleted: ${e.message}")
                }
            }
        }
        subscribed.await()
    }

    /** Deletes the previews of [ids] in one transaction on the writer context. Announces nothing. */
    private suspend fun delete(ids: List<PhotoId>): SaveResult<Unit> = withContext(dispatchers.writer) {
        var firstFailure: SQLException? = null
        try {
            database.transaction {
                try {
                    ids.forEach { queries.deletePreview(it.value) }
                } catch (e: SQLException) {
                    firstFailure = e
                    throw e
                }
            }
        } catch (e: SQLException) {
            val cause = firstFailure ?: e
            return@withContext if (SqliteFailures.isDiskFull(cause)) SaveResult.DiskFull else throw cause
        }
        SaveResult.Ok(Unit)
    }

    override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> =
        withContext(dispatchers.io) {
            val found = HashMap<PhotoId, Fingerprint>()
            // Chunks keep each query under SQLite's limit on the number of variables.
            ids.chunked(FINGERPRINT_CHUNK).forEach { chunk ->
                queries.fingerprintsOf(chunk.map { it.value }).executeAsList().forEach {
                    found[PhotoId(it.photo_id)] = Fingerprint(it.size_bytes, it.modified_at)
                }
            }
            found
        }

    override suspend fun get(id: PhotoId): StoredPreview? = withContext(dispatchers.io) {
        queries.previewById(id.value).executeAsOneOrNull()?.let {
            StoredPreview(PhotoId(it.photo_id), LocationKey(it.location_key), Fingerprint(it.size_bytes, it.modified_at), it.jpeg)
        }
    }

    /** Closes the database's connections. */
    override fun close() = driver.close()

    companion object {
        private const val FINGERPRINT_CHUNK = 500
        private const val STORED_BUFFER = 64

        /** The development generation of `previews.db`. */
        const val GENERATION: Long = 1

        /**
         * Blocking. Opened for [catalogIdentity]: a file filled for another catalog, or of another
         * generation, is replaced by an empty one.
         */
        fun open(
            file: Path,
            catalogIdentity: CatalogIdentity,
            dispatchers: AppDispatchers,
            extraConnectionProperties: Map<String, String> = emptyMap(),
        ): StoreOpenResult<ThumbStore> =
            when (
                val result = DevelopmentStoreFile(
                    file, GENERATION, IdentityRule.FilledFor(catalogIdentity), PreviewDatabase.Schema,
                    storeConnectionProperties(extraConnectionProperties),
                ).open()
            ) {
                is StoreOpenResult.Opened -> StoreOpenResult.Opened(
                    ThumbStore(result.store.driver, PreviewDatabase(result.store.driver), dispatchers),
                    result.replacement,
                )
                is StoreOpenResult.Damaged -> result
                is StoreOpenResult.Failed -> result
            }
    }
}
