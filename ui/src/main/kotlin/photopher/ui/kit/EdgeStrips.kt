package photopher.ui.kit

/** The left or right edge of the window in full window mode. */
enum class EdgeSide { LEFT, RIGHT }

/**
 * Where the pointer brings in **Previous** or **Next** in full window mode: the strips along the window's left and right
 * edges, from below **Leave full window** to the bottom, so they never overlap it. Pure.
 */
object EdgeStrips {
    /** The edge whose strip the point [x], [y] is in, or null. The strips are [stripWidth] wide and start [stripTop] down. All in pixels. */
    fun sideAt(x: Float, y: Float, windowWidth: Float, stripWidth: Float, stripTop: Float): EdgeSide? = when {
        y < stripTop -> null
        x < stripWidth -> EdgeSide.LEFT
        x >= windowWidth - stripWidth -> EdgeSide.RIGHT
        else -> null
    }
}
