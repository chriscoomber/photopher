package photopher.tools.perfdata.make

import photopher.tools.perfdata.plan.PlannedFile
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.FileTime
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Writes planned files into the library folder, in parallel. Every file is written as `<name>.part`, its
 * modified time set, then moved to its name, so a file with its final name is complete. Blocking.
 */
internal class LibraryWriter(private val libraryDir: Path, private val makers: PictureMakers, private val parallelism: Int) {
    /** Makes and writes [files], calling [progress] with the count done so far after each; the first failure is thrown after the rest stop. */
    fun write(files: List<PlannedFile>, progress: (Int) -> Unit = {}) {
        if (files.isEmpty()) return
        val pool = Executors.newFixedThreadPool(parallelism.coerceAtLeast(1))
        try {
            val done = java.util.concurrent.atomic.AtomicInteger()
            val futures = files.map { file -> pool.submit(Callable { writeOne(file); progress(done.incrementAndGet()) }) }
            futures.forEach { future ->
                try {
                    future.get()
                } catch (e: java.util.concurrent.ExecutionException) {
                    pool.shutdownNow()
                    throw e.cause ?: e
                }
            }
        } finally {
            pool.shutdown()
        }
    }

    /** Writes one file, replacing any earlier one. */
    fun writeOne(file: PlannedFile) {
        val target = libraryDir.resolve(file.relativePath)
        createFolders(file)
        val part = target.resolveSibling(target.fileName.toString() + ".part")
        Files.write(part, makers.make(file))
        Files.setLastModifiedTime(part, FileTime.fromMillis(file.modifiedAtMillis))
        Files.move(part, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    /** Creates the file's folders; the ones the plan lists get the hidden attribute when they are made. */
    private fun createFolders(file: PlannedFile) {
        val parent = libraryDir.resolve(file.relativePath).parent
        if (Files.isDirectory(parent)) return
        Files.createDirectories(parent)
        for (hidden in file.hiddenFolders) {
            try {
                Files.setAttribute(libraryDir.resolve(hidden), "dos:hidden", true)
            } catch (_: UnsupportedOperationException) {
                // Not Windows: nothing to hide with.
            }
        }
    }
}
