package photopher.data.store

import org.sqlite.SQLiteException
import java.util.Properties

/** Classifies sqlite-jdbc exceptions by primary result code (code and 0xFF), walking the cause chain. */
internal object SqliteFailures {
    private const val SQLITE_ERROR = 1
    private const val SQLITE_FULL = 13
    private const val SQLITE_CORRUPT = 11
    private const val SQLITE_NOTADB = 26

    /** True when the database or disk is full. */
    fun isDiskFull(e: Throwable): Boolean = primaryCodes(e).any { it == SQLITE_FULL }

    /** True when the file is corrupt or not a database at all. */
    fun isDamaged(e: Throwable): Boolean = primaryCodes(e).any { it == SQLITE_CORRUPT || it == SQLITE_NOTADB }

    /** True for a plain SQL error that says a table does not exist (a store with no meta table). */
    fun isNoSuchTable(e: Throwable): Boolean =
        generateSequence(e) { it.cause }.any {
            it is SQLiteException && (it.resultCode.code and 0xFF) == SQLITE_ERROR && it.message.orEmpty().contains("no such table")
        }

    private fun primaryCodes(e: Throwable): List<Int> =
        generateSequence(e) { it.cause }.filterIsInstance<SQLiteException>().map { it.resultCode.code and 0xFF }.toList()
}

/**
 * The connection settings every store uses, plus [extra] (tests set `max_page_count`). sqlite-jdbc
 * applies them to each connection it opens.
 */
internal fun storeConnectionProperties(extra: Map<String, String> = emptyMap()): Properties =
    Properties().apply {
        setProperty("journal_mode", "WAL")
        setProperty("foreign_keys", "true")
        setProperty("synchronous", "NORMAL")
        setProperty("busy_timeout", "5000")
        extra.forEach { (key, value) -> setProperty(key, value) }
    }

