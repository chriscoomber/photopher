package photopher.core.grouping

import photopher.core.photo.PhotoId
import java.time.YearMonth

/**
 * One snapshot's photos as a single list, worked out once from [photosInOrder] (every photo in the fixed photo order).
 * Immutable after construction.
 */
internal class AllPhotosIndex(photosInOrder: List<OrderedPhoto>) {
    private val photos: List<PhotoId> = photosInOrder.map { it.summary.id }
    private val headings: List<MonthHeading> = buildList {
        // The order puts a month's photos together, and those with no date after all others.
        photosInOrder.forEachIndexed { place, photo ->
            val month = photo.summary.takenAt?.let { YearMonth.of(it.year, it.month) }
            if (isEmpty() || last().month != month) add(MonthHeading(place, month))
        }
    }

    /** The list: the only level of its way of showing. */
    fun topLevel(): GroupLevel = GroupLevel(GroupKey.Top(ShowBy.ALL_PHOTOS), emptyList(), photos, headings = headings)
}
