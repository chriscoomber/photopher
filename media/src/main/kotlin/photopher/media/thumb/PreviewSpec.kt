package photopher.media.thumb

/** Preview size and JPEG quality: one fixed value each. The quality is the highest one whose average preview stays within 19 KB in the performance baseline's sweep. */
object PreviewSpec {
    const val EDGE_PX = 240
    const val JPEG_QUALITY = 89
}
