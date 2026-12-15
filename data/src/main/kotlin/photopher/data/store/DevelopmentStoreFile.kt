package photopher.data.store

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import photopher.core.ports.CatalogIdentity
import photopher.data.Replacement
import photopher.data.StoreOpenResult
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import java.util.UUID

/** Which catalog identity a store file must carry. */
sealed interface IdentityRule {
    /** The catalog itself: keep the recorded identity; a new file records a new random one. */
    data object OwnNewIdentity : IdentityRule

    /** A store keyed by the catalog's photo IDs: it must carry [identity]; a new file records it. */
    data class FilledFor(val identity: CatalogIdentity) : IdentityRule
}

/** An opened store file: its driver and the catalog identity recorded in it. */
data class OpenedStoreFile(val driver: SqlDriver, val catalogIdentity: CatalogIdentity)

/**
 * Opens one store file, replacing it with an empty one when its development generation differs or
 * (for [IdentityRule.FilledFor]) it was filled for another catalog. Before the first release there
 * are no migrations: a store from another development generation is simply started afresh, and
 * nothing is shown about it.
 *
 * Used only by the store owners. Blocking; call off the UI thread. [newIdentity] is injected so
 * tests can fix it.
 */
class DevelopmentStoreFile(
    private val file: Path,
    private val generation: Long,
    private val identityRule: IdentityRule,
    private val schema: SqlSchema<QueryResult.Value<Unit>>,
    private val connectionProperties: Properties,
    private val newIdentity: () -> CatalogIdentity = { CatalogIdentity(UUID.randomUUID().toString()) },
) {
    /** Keeps, creates or replaces the file as described above. Never throws for a damaged or unopenable file. */
    fun open(): StoreOpenResult<OpenedStoreFile> {
        if (!Files.exists(file)) return create(Replacement.NONE)
        // Made inside the handling below: a driver that can't be made (say the SQLite library won't load) is a Failed result.
        var driver: SqlDriver? = null
        try {
            val opened = newDriver().also { driver = it }
            val recorded = readMeta(opened)
            val reason = when {
                recorded == null || recorded.generation != generation -> Replacement.OTHER_GENERATION
                identityRule is IdentityRule.FilledFor && recorded.identity != identityRule.identity.value -> Replacement.OTHER_CATALOG
                else -> return StoreOpenResult.Opened(OpenedStoreFile(opened, CatalogIdentity(recorded.identity)), Replacement.NONE)
            }
            opened.close()
            deleteFileAndSiblings()
            return create(reason)
        } catch (e: Exception) {
            driver?.let { closeQuietly(it) }
            return when {
                SqliteFailures.isNoSuchTable(e) -> try {
                    deleteFileAndSiblings()
                    create(Replacement.OTHER_GENERATION)
                } catch (deleteFailure: IOException) {
                    StoreOpenResult.Failed(deleteFailure)
                }
                SqliteFailures.isDamaged(e) -> StoreOpenResult.Damaged(e)
                else -> StoreOpenResult.Failed(e)
            }
        }
    }

    private class Meta(val generation: Long, val identity: String)

    private fun readMeta(driver: SqlDriver): Meta? =
        driver.executeQuery(
            null,
            "SELECT generation, catalog_identity FROM store_meta WHERE id = 1",
            { cursor ->
                QueryResult.Value(if (cursor.next().value) Meta(cursor.getLong(0)!!, cursor.getString(1)!!) else null)
            },
            0,
        ).value

    private fun create(reason: Replacement): StoreOpenResult<OpenedStoreFile> {
        val identity = when (identityRule) {
            is IdentityRule.OwnNewIdentity -> newIdentity()
            is IdentityRule.FilledFor -> identityRule.identity
        }
        var driver: SqlDriver? = null
        return try {
            val created = newDriver().also { driver = it }
            // One transaction, so a failure never leaves a store with a schema but no meta row.
            object : TransacterImpl(created) {}.transaction {
                schema.create(created).value
                created.execute(
                    null,
                    "INSERT INTO store_meta(id, generation, catalog_identity) VALUES (1, ?, ?)",
                    2,
                ) {
                    bindLong(0, generation)
                    bindString(1, identity.value)
                }.value
            }
            StoreOpenResult.Opened(OpenedStoreFile(created, identity), reason)
        } catch (e: Exception) {
            driver?.let { closeQuietly(it) }
            try {
                deleteFileAndSiblings()
            } catch (_: IOException) {
                // The creation failure is the one worth reporting.
            }
            StoreOpenResult.Failed(e)
        }
    }

    // Created without the schema-aware constructor, so SQLDelight's own user_version stays untouched.
    private fun newDriver(): SqlDriver = JdbcSqliteDriver("jdbc:sqlite:$file", connectionProperties)

    // Used while already handling another failure, which is the one worth reporting.
    private fun closeQuietly(driver: SqlDriver) {
        try {
            driver.close()
        } catch (_: Exception) {
        }
    }

    private fun deleteFileAndSiblings() {
        listOf("", "-wal", "-shm", "-journal").forEach { Files.deleteIfExists(file.resolveSibling(file.fileName.toString() + it)) }
    }
}
