package photopher.platform.files

import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.NotDirectoryException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

/** The listing for systems other than Windows (and tests): NIO with links never followed. */
internal class PortableLister : Lister {
    override fun list(dir: Path): RawListResult {
        val entries = mutableListOf<ListedEntry>()
        try {
            Files.newDirectoryStream(dir).use { stream ->
                for (child in stream) {
                    // A child whose attributes can't be read (it vanished, say) is left out.
                    val entry = (entry(child) as? FileResult.Ok)?.value ?: continue
                    entries += entry
                }
            }
        } catch (_: NoSuchFileException) {
            return RawListResult.NotListed(ListResult.Absent)
        } catch (_: AccessDeniedException) {
            return RawListResult.NotListed(ListResult.NotAllowed)
        } catch (_: NotDirectoryException) {
            return RawListResult.NotListed(ListResult.Failed("not a folder"))
        } catch (e: IOException) {
            return RawListResult.NotListed(ListResult.Failed(e.message ?: e::class.java.simpleName))
        }
        return RawListResult.Listed(entries)
    }

    override fun entry(path: Path): FileResult<ListedEntry> =
        try {
            val attributes = Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
            val name = path.fileName?.toString() ?: path.toString()
            val kind = when {
                attributes.isSymbolicLink -> EntryKind.LINK
                attributes.isDirectory -> EntryKind.DIRECTORY
                else -> EntryKind.FILE
            }
            FileResult.Ok(
                ListedEntry(
                    DirEntry(name, kind, attributes.size(), attributes.lastModifiedTime().toMillis(), hidden = name.startsWith("."), system = false),
                    raw = null,
                ),
            )
        } catch (_: NoSuchFileException) {
            FileResult.Absent
        } catch (_: AccessDeniedException) {
            FileResult.NotAllowed
        } catch (e: IOException) {
            FileResult.Failed(e.message ?: e::class.java.simpleName)
        }
}
