package photopher.core.concurrency

import kotlinx.coroutines.CoroutineDispatcher

/**
 * The execution contexts the app runs work on, created once at start-up. Each class switches to
 * the one it needs; tests pass test dispatchers.
 *
 * @property io file and database reads
 * @property cpu decoding and other computing, one fewer worker than hardware threads
 * @property writer the one context that writes to the stores
 * @property library the one context that changes the library snapshot (one task at a time)
 * @property ai the AI edition's model work
 */
data class AppDispatchers(
    val io: CoroutineDispatcher,
    val cpu: CoroutineDispatcher,
    val writer: CoroutineDispatcher,
    val library: CoroutineDispatcher,
    val ai: CoroutineDispatcher,
)
