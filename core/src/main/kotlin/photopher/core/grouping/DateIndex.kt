package photopher.core.grouping

import photopher.core.photo.PhotoId
import java.time.Month

/**
 * One snapshot's photos by the year and month recorded in them, worked out once from [photosInOrder] (every photo in
 * the fixed photo order). Immutable after construction.
 *
 * @param monthName a month's name on its tile, in the UI language
 */
internal class DateIndex(photosInOrder: List<OrderedPhoto>, private val monthName: (Month) -> String) {
    // The photos come newest first, so the years, and the months within each, are added newest first too.
    private val years = LinkedHashMap<Int, LinkedHashMap<Month, MutableList<PhotoId>>>()
    private val undated = ArrayList<PhotoId>()

    init {
        for (photo in photosInOrder) {
            val takenAt = photo.summary.takenAt
            val group = if (takenAt == null) undated else years.getOrPut(takenAt.year) { LinkedHashMap() }.getOrPut(takenAt.month) { ArrayList() }
            group += photo.summary.id
        }
    }

    /** A tile for each year, then the photos with no date. */
    fun topLevel(): GroupLevel {
        val tiles = years.map { (year, months) -> tile(GroupKey.Year(year), nameOf(year), months.values) }
        return GroupLevel(GroupKey.Top(ShowBy.DATE_TAKEN), tiles, undated)
    }

    /** A tile for each month of the year, or null when no photo was taken in it. */
    fun yearLevel(key: GroupKey.Year): GroupLevel? {
        val months = years[key.year] ?: return null
        val tiles = months.map { (month, photos) -> tile(GroupKey.Month(key.year, month), monthName(month), listOf(photos)) }
        return GroupLevel(key, tiles, emptyList(), listOf(yearPart(key.year)))
    }

    /** The month's photos, or null when it has none. */
    fun monthLevel(key: GroupKey.Month): GroupLevel? {
        val photos = years[key.year]?.get(key.month) ?: return null
        return GroupLevel(key, emptyList(), photos, listOf(yearPart(key.year), PathPart(monthName(key.month), key)))
    }

    private fun yearPart(year: Int) = PathPart(nameOf(year), GroupKey.Year(year))

    // Plain digits: a year is never written with a thousands separator.
    private fun nameOf(year: Int): String = year.toString()

    /** The tile of the photos in [parts], which follow one another in the photo order. */
    private fun tile(key: GroupKey, name: String, parts: Collection<List<PhotoId>>) =
        GroupTile(key, name, parts.sumOf { it.size }, parts.asSequence().flatten().take(COLLAGE_SIZE).toList(), place = null)
}
