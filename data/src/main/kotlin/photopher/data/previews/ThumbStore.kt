package photopher.data.previews

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.withContext
import photopher.core.concurrency.AppDispatchers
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
 * C-ThumbStore (partial): owns `previews.db`. Writes run on the writer context, reads on the IO
 * context, as in the catalog.
 */
class ThumbStore private constructor(
    private val driver: SqlDriver,
    database: PreviewDatabase,
    private val dispatchers: AppDispatchers,
) : ThumbnailStore, AutoCloseable {

    private val queries = database.previewQueries

    override suspend fun put(preview: StoredPreview): SaveResult<Unit> = withContext(dispatchers.writer) {
        try {
            queries.upsertPreview(
                preview.photoId.value,
                preview.locationKey.value,
                preview.fingerprint.sizeBytes,
                preview.fingerprint.modifiedAtMillis,
                preview.jpeg,
            )
            SaveResult.Ok(Unit)
        } catch (e: SQLException) {
            if (SqliteFailures.isDiskFull(e)) SaveResult.DiskFull else throw e
        }
    }

    override suspend fun get(id: PhotoId): StoredPreview? = withContext(dispatchers.io) {
        queries.previewById(id.value).executeAsOneOrNull()?.let {
            StoredPreview(PhotoId(it.photo_id), LocationKey(it.location_key), Fingerprint(it.size_bytes, it.modified_at), it.jpeg)
        }
    }

    /** Closes the database's connections. */
    override fun close() = driver.close()

    companion object {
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
