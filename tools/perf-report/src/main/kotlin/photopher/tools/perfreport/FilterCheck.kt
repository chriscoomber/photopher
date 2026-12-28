package photopher.tools.perfreport

import photopher.core.photo.Verdict
import photopher.tools.perfdata.files.ManifestEntry
import photopher.tools.perfdata.plan.FileKind

/** Compares what the first scan decided about each image with what the library's manifest says it is. Pure. */
internal object FilterCheck {
    /**
     * How many of [manifest]'s photos were left out and how many of its non-photos were shown as photos, each out of
     * those with a verdict ([verdictOf]; null for a file the catalog has no row for). Damaged files don't count.
     */
    fun line(manifest: List<ManifestEntry>, verdictOf: (ManifestEntry) -> Verdict?): String {
        fun verdictsOf(kind: FileKind) = manifest.filter { it.kind == kind }.mapNotNull(verdictOf)
        val photos = verdictsOf(FileKind.PHOTO)
        val others = verdictsOf(FileKind.NON_PHOTO)
        return "Photo filter: ${photos.count { it == Verdict.LEFT_OUT }} of ${photos.size} photos left out by mistake, " +
            "${others.count { it == Verdict.PHOTO }} of ${others.size} non-photos shown as photos"
    }
}
