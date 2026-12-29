package photopher.ui.kit

/** One part of a grid with headings: [cells] cells under a heading. [key] names the part, and is unique in its grid. */
data class GridPart(val key: Any, val cells: Int)

/** A place in a grid: an [item] at its top edge, scrolled [offset] pixels past the item's own top. */
internal data class GridSpot(val item: Int, val offset: Int)

/**
 * The items of a grid with headings, in order: for each of [parts] its heading, then its cells, taken in turn from [cells].
 * An item's number counts headings and cells alike, as the lazy grid does. Immutable; [cells] must not change afterwards.
 */
internal class HeadedGridItems<T>(val parts: List<GridPart>, val cells: List<T>) {
    // One more than there are parts: the last entry is the number of all items.
    private val headingItems = IntArray(parts.size + 1).also { items ->
        parts.forEachIndexed { part, it -> items[part + 1] = items[part] + 1 + it.cells }
    }

    /** How many items there are, headings and cells together. */
    val count: Int get() = headingItems.last()

    /** The part that [item] is in, or the last part for an item past the end; -1 when there are no parts. */
    fun partOf(item: Int): Int = lastAtMost(parts.size, item) { headingItems[it] }

    /** The number of [part]'s heading among the items. */
    fun headingItem(part: Int): Int = headingItems[part]

    /** The place in [cells] of the first cell of [part]. Every part before it has one heading among the items. */
    fun firstCell(part: Int): Int = headingItems[part] - part

    /** What identifies [item] in any later grid too: its part's key for a heading, else the cell itself. */
    private fun identityOf(item: Int): Any? {
        val part = partOf(item)
        return if (item == headingItems[part]) parts[part].key else cells[item - part - 1]
    }

    /**
     * Where to scroll to when these items take the place of [old], which was at [spot]: the top when it was at the very top,
     * so what is new there shows; else where the first item in view now is, or the first after it that is still there. Null when
     * none of them is: then the grid itself settles at its end.
     */
    fun spotAfter(old: HeadedGridItems<T>, spot: GridSpot): GridSpot? {
        if (spot == GridSpot(0, 0)) return spot
        val now = HashMap<Any?, Int>(count * 2)
        for (item in 0 until count) now[identityOf(item)] = item
        for (item in spot.item until old.count) now[old.identityOf(item)]?.let { return GridSpot(it, spot.offset) }
        return null
    }
}

/** The last of the numbers 0 until [size] whose [value], which rises with the number, is at most [limit]; -1 when none is. */
internal inline fun lastAtMost(size: Int, limit: Int, value: (Int) -> Int): Int {
    var low = -1
    var high = size - 1
    while (low < high) {
        val middle = (low + high + 1) ushr 1
        if (value(middle) <= limit) low = middle else high = middle - 1
    }
    return low
}
