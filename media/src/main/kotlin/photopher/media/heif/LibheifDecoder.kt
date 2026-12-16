package photopher.media.heif

import photopher.core.photo.PixelSize
import photopher.core.ports.RgbaPicture
import photopher.media.heif.bindings.Libheif
import photopher.media.heif.bindings.heif_error
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout

/**
 * [HeicDecoder] over the bundled libheif, called through the generated Java 25 foreign-function
 * bindings. Only made by [LibheifLoader] after the libraries are loaded.
 *
 * Each decode has its own libheif context and uses one libheif thread, because the parallelism comes
 * from the CPU context's workers. It runs on the caller's thread; a native call cannot be interrupted.
 */
internal class LibheifDecoder internal constructor() : HeicDecoder {
    override fun hasHevcDecoder(): Boolean = Libheif.heif_have_decoder_for_format(Libheif.heif_compression_HEVC()) != 0

    override fun hasHevcEncoder(): Boolean = Libheif.heif_have_encoder_for_format(Libheif.heif_compression_HEVC()) != 0

    override fun decode(bytes: ByteArray, minShortSide: Int?): HeicDecodeResult =
        Arena.ofConfined().use { arena ->
            try {
                decodeIn(arena, bytes, minShortSide) ?: HeicDecodeResult.Damaged
            } catch (_: LibheifFailure) {
                HeicDecodeResult.Damaged
            }
        }

    /** A libheif call reported an error, or gave back nothing usable. Stays inside this class. */
    private class LibheifFailure : Exception()

    private fun requireOk(error: MemorySegment) {
        if (heif_error.code(error) != Libheif.heif_error_Ok()) throw LibheifFailure()
    }

    /** Pointer-sized slot for an out parameter. */
    private fun Arena.pointerSlot(): MemorySegment = allocate(ValueLayout.ADDRESS)

    private fun MemorySegment.pointer(): MemorySegment {
        val pointer = get(ValueLayout.ADDRESS, 0)
        if (pointer == MemorySegment.NULL) throw LibheifFailure()
        return pointer
    }

    private fun decodeIn(arena: Arena, bytes: ByteArray, minShortSide: Int?): HeicDecodeResult.Decoded? {
        // libheif reads this memory without copying it, so it must outlive the context: it lives as long as the arena.
        val data = arena.allocate(maxOf(bytes.size, 1).toLong())
        MemorySegment.copy(bytes, 0, data, ValueLayout.JAVA_BYTE, 0, bytes.size)

        val context = Libheif.heif_context_alloc()
        if (context == MemorySegment.NULL) throw LibheifFailure()
        val handles = mutableListOf<MemorySegment>()
        var image = MemorySegment.NULL
        try {
            Libheif.heif_context_set_max_decoding_threads(context, 1)
            requireOk(Libheif.heif_context_read_from_memory_without_copy(arena, context, data, bytes.size.toLong(), MemorySegment.NULL))

            val primarySlot = arena.pointerSlot()
            requireOk(Libheif.heif_context_get_primary_image_handle(arena, context, primarySlot))
            val primary = primarySlot.pointer()
            handles += primary

            var toDecode = primary
            var source = HeicSource.PRIMARY
            if (minShortSide != null) {
                thumbnailCovering(arena, primary, minShortSide, handles)?.let {
                    toDecode = it
                    source = HeicSource.THUMBNAIL
                }
            }

            val imageSlot = arena.pointerSlot()
            // NULL options: the container's rotation and mirroring are applied, also for a thumbnail.
            requireOk(
                Libheif.heif_decode_image(
                    arena, toDecode, imageSlot,
                    Libheif.heif_colorspace_RGB(), Libheif.heif_chroma_interleaved_RGBA(), MemorySegment.NULL,
                ),
            )
            image = imageSlot.pointer()
            return HeicDecodeResult.Decoded(copyPixels(arena, image), source)
        } finally {
            if (image != MemorySegment.NULL) Libheif.heif_image_release(image)
            handles.asReversed().forEach { Libheif.heif_image_handle_release(it) }
            Libheif.heif_context_free(context)
        }
    }

    /** Opens the embedded thumbnails of [primary] and returns the one [ThumbnailChoice] picks, or null. Opened handles are added to [handles] so the caller releases them all. */
    private fun thumbnailCovering(arena: Arena, primary: MemorySegment, minShortSide: Int, handles: MutableList<MemorySegment>): MemorySegment? {
        val count = Libheif.heif_image_handle_get_number_of_thumbnails(primary)
        if (count <= 0) return null
        val ids = arena.allocate(ValueLayout.JAVA_INT, count.toLong())
        val listed = Libheif.heif_image_handle_get_list_of_thumbnail_IDs(primary, ids, count)
        val thumbnails = (0 until listed).map { index ->
            val slot = arena.pointerSlot()
            requireOk(Libheif.heif_image_handle_get_thumbnail(arena, primary, ids.getAtIndex(ValueLayout.JAVA_INT, index.toLong()), slot))
            val handle = slot.pointer()
            handles += handle
            handle
        }
        val sizes = thumbnails.map { PixelSize(Libheif.heif_image_handle_get_width(it), Libheif.heif_image_handle_get_height(it)) }
        return ThumbnailChoice.choose(sizes, minShortSide)?.let { thumbnails[it] }
    }

    /** Copies the interleaved RGBA plane into packed rows; libheif's stride may be wider than 4 x width. */
    private fun copyPixels(arena: Arena, image: MemorySegment): RgbaPicture {
        val width = Libheif.heif_image_get_primary_width(image)
        val height = Libheif.heif_image_get_primary_height(image)
        if (width <= 0 || height <= 0) throw LibheifFailure()
        val strideSlot = arena.allocate(ValueLayout.JAVA_LONG)
        val plane = Libheif.heif_image_get_plane_readonly2(image, Libheif.heif_channel_interleaved(), strideSlot)
        if (plane == MemorySegment.NULL) throw LibheifFailure()
        val stride = strideSlot.get(ValueLayout.JAVA_LONG, 0)
        // A header can claim any size: refuse what cannot fit one array before allocating anything.
        val packedSize = RgbaLayout.packedSize(width, height, stride.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            ?: throw LibheifFailure()
        val rowBytes = 4L * width
        val pixels = ByteArray(packedSize)
        val source = plane.reinterpret(stride * height)
        for (row in 0 until height) {
            MemorySegment.copy(source, ValueLayout.JAVA_BYTE, row * stride, pixels, (row * rowBytes).toInt(), rowBytes.toInt())
        }
        return RgbaPicture(width, height, pixels)
    }
}
