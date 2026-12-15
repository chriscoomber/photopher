package photopher.media.heif

/** Size arithmetic for a decoded interleaved RGBA plane, kept apart from the native calls so it can be tested. */
internal object RgbaLayout {
    /**
     * The packed RGBA byte count (4 x [width] x [height]) of a decoded plane whose rows are [stride]
     * bytes apart, or null when the plane cannot be copied into one array: a size that is not
     * positive, a [stride] shorter than one row, or a packed size or a source size
     * (`stride x height`) above `Int.MAX_VALUE`. A HEIC header can claim any size, so this is
     * checked in `Long` before anything is allocated. Pure.
     */
    fun packedSize(width: Int, height: Int, stride: Int): Int? {
        if (width <= 0 || height <= 0) return null
        if (stride.toLong() < 4L * width) return null
        val packed = 4L * width * height
        val source = stride.toLong() * height
        if (packed > Int.MAX_VALUE || source > Int.MAX_VALUE) return null
        return packed.toInt()
    }
}
