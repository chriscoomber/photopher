package photopher.data.store

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.db.QueryResult.Companion.Unit as DoneResult
import org.junit.jupiter.api.io.TempDir
import photopher.core.ports.CatalogIdentity
import photopher.data.Replacement
import photopher.data.StoreOpenResult
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DevelopmentStoreFileTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("store.db")

    private val schema = object : SqlSchema<QueryResult.Value<Unit>> {
        override val version = 1L
        override fun create(driver: SqlDriver): QueryResult.Value<Unit> {
            // Real schemas declare store_meta themselves; this tiny one does the same.
            driver.execute(null, "CREATE TABLE store_meta(id INTEGER PRIMARY KEY, generation INTEGER NOT NULL, catalog_identity TEXT NOT NULL)", 0).value
            driver.execute(null, "CREATE TABLE thing(id INTEGER)", 0).value
            return DoneResult
        }
        override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long, vararg callbacks: app.cash.sqldelight.db.AfterVersion) = DoneResult
    }

    private val failingSchema = object : SqlSchema<QueryResult.Value<Unit>> by schema {
        override fun create(driver: SqlDriver): QueryResult.Value<Unit> = error("cannot create")
    }

    private fun store(generation: Long = 1, rule: IdentityRule = IdentityRule.OwnNewIdentity, newIdentity: String = "new-id", with: SqlSchema<QueryResult.Value<Unit>> = schema) =
        DevelopmentStoreFile(file, generation, rule, with, storeConnectionProperties()) { CatalogIdentity(newIdentity) }

    private fun SqlDriver.scalar(sql: String): String? =
        executeQuery(null, sql, { QueryResult.Value(if (it.next().value) it.getString(0) else null) }, 0).value

    private fun StoreOpenResult<OpenedStoreFile>.opened(): StoreOpenResult.Opened<OpenedStoreFile> {
        if (this is StoreOpenResult.Failed) throw AssertionError("open failed", cause)
        return assertIs(this)
    }

    @Test
    fun `creates a new store with the current generation`() {
        val opened = store(generation = 7).open().opened()
        assertEquals(Replacement.NONE, opened.replacement)
        assertEquals("7", opened.store.driver.scalar("SELECT generation FROM store_meta"))
        opened.store.driver.close()
    }

    @Test
    fun `keeps a store whose generation matches`() {
        val first = store().open().opened().store
        first.driver.execute(null, "INSERT INTO thing VALUES (1)", 0).value
        first.driver.close()
        val second = store(newIdentity = "other").open().opened()
        assertEquals(Replacement.NONE, second.replacement)
        assertEquals("1", second.store.driver.scalar("SELECT id FROM thing"))
        second.store.driver.close()
    }

    @Test
    fun `replaces a store whose generation differs with an empty one`() {
        val first = store(generation = 1).open().opened().store
        first.driver.execute(null, "INSERT INTO thing VALUES (1)", 0).value
        first.driver.close()
        val second = store(generation = 2).open().opened()
        assertEquals(Replacement.OTHER_GENERATION, second.replacement)
        assertEquals(null, second.store.driver.scalar("SELECT id FROM thing"))
        second.store.driver.close()
    }

    @Test
    fun `replaces a store with no meta table`() {
        val plain = store().open().opened().store
        plain.driver.execute(null, "DROP TABLE store_meta", 0).value
        plain.driver.close()
        val reopened = store().open().opened()
        assertEquals(Replacement.OTHER_GENERATION, reopened.replacement)
        assertEquals("1", reopened.store.driver.scalar("SELECT generation FROM store_meta"))
        reopened.store.driver.close()
    }

    @Test
    fun `records a new identity for a store that owns its identity`() {
        val opened = store(newIdentity = "fresh").open().opened().store
        assertEquals(CatalogIdentity("fresh"), opened.catalogIdentity)
        assertEquals("fresh", opened.driver.scalar("SELECT catalog_identity FROM store_meta"))
        opened.driver.close()
    }

    @Test
    fun `records the given identity for a store filled for a catalog`() {
        val rule = IdentityRule.FilledFor(CatalogIdentity("cat-1"))
        val opened = store(rule = rule).open().opened().store
        assertEquals(CatalogIdentity("cat-1"), opened.catalogIdentity)
        assertEquals("cat-1", opened.driver.scalar("SELECT catalog_identity FROM store_meta"))
        opened.driver.close()
    }

    @Test
    fun `replaces a store filled for another catalog with an empty one`() {
        val first = store(rule = IdentityRule.FilledFor(CatalogIdentity("cat-1"))).open().opened().store
        first.driver.execute(null, "INSERT INTO thing VALUES (1)", 0).value
        first.driver.close()
        val second = store(rule = IdentityRule.FilledFor(CatalogIdentity("cat-2"))).open().opened()
        assertEquals(Replacement.OTHER_CATALOG, second.replacement)
        assertEquals(null, second.store.driver.scalar("SELECT id FROM thing"))
        assertEquals("cat-2", second.store.driver.scalar("SELECT catalog_identity FROM store_meta"))
        second.store.driver.close()
    }

    @Test
    fun `keeps a store filled for this catalog`() {
        val rule = IdentityRule.FilledFor(CatalogIdentity("cat-1"))
        val first = store(rule = rule).open().opened().store
        first.driver.execute(null, "INSERT INTO thing VALUES (1)", 0).value
        first.driver.close()
        val second = store(rule = rule).open().opened()
        assertEquals(Replacement.NONE, second.replacement)
        assertEquals("1", second.store.driver.scalar("SELECT id FROM thing"))
        second.store.driver.close()
    }

    @Test
    fun `reports a file that is not a database as damaged and leaves it in place`() {
        Files.writeString(file, "this is just a text file, not a database at all, ".repeat(20))
        assertIs<StoreOpenResult.Damaged>(store().open())
        assertTrue(Files.exists(file))
        assertTrue(Files.readString(file).startsWith("this is just"))
    }

    @Test
    fun `deletes a half-made file when creating it fails`() {
        assertIs<StoreOpenResult.Failed>(store(with = failingSchema).open())
        listOf("", "-wal", "-shm", "-journal").forEach {
            assertFalse(Files.exists(dir.resolve("store.db$it")), "store.db$it should not exist")
        }
    }

    @Test
    fun `reports a failed result when the old file cannot be removed`() {
        val plain = store().open().opened().store
        plain.driver.execute(null, "DROP TABLE store_meta", 0).value
        plain.driver.close()
        // A non-empty folder where a leftover journal would be makes the delete fail, on every system.
        val blocker = Files.createDirectories(dir.resolve("store.db-journal"))
        Files.writeString(blocker.resolve("keep.txt"), "x")
        assertIs<StoreOpenResult.Failed>(store().open())
    }

    @Test
    fun `turns on write-ahead logging and foreign keys`() {
        val opened = store().open().opened().store
        assertEquals("wal", opened.driver.scalar("PRAGMA journal_mode"))
        assertEquals("1", opened.driver.scalar("PRAGMA foreign_keys"))
        opened.driver.close()
    }
}
