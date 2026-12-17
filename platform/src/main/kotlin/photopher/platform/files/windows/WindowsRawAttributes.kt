package photopher.platform.files.windows

import photopher.core.files.FileResult
import photopher.platform.files.RawAttributeReader
import photopher.platform.files.RawAttributesResult
import java.nio.file.Path

/** Raw attribute bits and reparse tag from the same find call the listing uses. Blocking. */
internal class WindowsRawAttributes(private val lister: WindowsLister) : RawAttributeReader {
    override fun read(path: Path): RawAttributesResult =
        when (val result = lister.entry(path)) {
            is FileResult.Ok -> RawAttributesResult.Found(checkNotNull(result.value.raw))
            FileResult.Absent -> RawAttributesResult.Absent
            FileResult.NotAllowed -> RawAttributesResult.Failed("access denied")
            FileResult.Refused -> RawAttributesResult.Failed("refused by the guard")
            is FileResult.Failed -> RawAttributesResult.Failed(result.reason)
        }
}
