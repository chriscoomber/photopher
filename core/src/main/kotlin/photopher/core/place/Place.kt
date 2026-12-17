package photopher.core.place

import photopher.core.ports.AllowedPlaces
import java.nio.file.Path

/** Which drive a file is on (an identity that survives the drive letter changing). */
@JvmInline
value class DriveIdentity(val value: String)

/** The comparison key of a path (see [PathKeyPolicy]). */
@JvmInline
value class PathKey(val value: String)

/** Drive identity plus the file's path key; stored beside previews. */
@JvmInline
value class LocationKey(val value: String)

/** Where an image file is: its drive, its folder's path as given by the OS, its file name. */
data class ImageLocation(val drive: DriveIdentity, val folderPath: String, val fileName: String)

/** The comparison key of a path. Pure. */
fun interface PathKeyPolicy {
    /** The key two paths share when the OS treats them as the same path. */
    fun keyOf(path: String): PathKey
}

/** Windows: each UTF-16 unit through [Character.toUpperCase]; no normalisation. */
object UpperCaseUtf16PathKeys : PathKeyPolicy {
    override fun keyOf(path: String): PathKey =
        PathKey(String(CharArray(path.length) { Character.toUpperCase(path[it]) }))
}

/** Case-sensitive platforms: the path unchanged. */
object UnchangedPathKeys : PathKeyPolicy {
    override fun keyOf(path: String): PathKey = PathKey(path)
}

/** "<drive identity>|<folder path key>/<file name key>". File names never contain '/'. */
fun PathKeyPolicy.locationKeyOf(location: ImageLocation): LocationKey =
    LocationKey("${location.drive.value}|${keyOf(location.folderPath).value}/${keyOf(location.fileName).value}")

/** The ID of a folder the user asked Photopher to track. */
@JvmInline
value class TrackedFolderId(val value: Long)

/** The ID of a folder row in the catalog (any folder a photo was found in, tracked or not). */
@JvmInline
value class FolderId(val value: Long)

/**
 * True when [inner] is this place or lies inside it: equal keys, or [inner] starts with this key
 * followed by [separator]. A key that already ends with [separator] (a drive top) needs only the prefix.
 */
fun PathKey.covers(inner: PathKey, separator: Char = java.io.File.separatorChar): Boolean {
    val outerText = value
    val innerText = inner.value
    if (outerText == innerText) return true
    if (!innerText.startsWith(outerText)) return false
    return outerText.endsWith(separator) || innerText[outerText.length] == separator
}

/**
 * An immutable list of allowed places, compared by path key with a separator boundary, so
 * `Pictures2` is not inside `Pictures`.
 */
class PlaceList(paths: Collection<Path>, private val pathKeys: PathKeyPolicy) : AllowedPlaces {
    private val keys: List<PathKey> = paths.map { pathKeys.keyOf(it.toString()) }

    override fun allows(path: Path): Boolean {
        val key = pathKeys.keyOf(path.toString())
        return keys.any { it.covers(key) }
    }
}
