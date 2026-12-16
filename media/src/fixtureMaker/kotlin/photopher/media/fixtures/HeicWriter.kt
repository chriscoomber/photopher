package photopher.media.fixtures

import photopher.media.fixtures.heif.bindings.Libheif
import photopher.media.fixtures.heif.bindings.heif_encoding_options
import photopher.media.fixtures.heif.bindings.heif_error
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.nio.file.Files
import java.nio.file.Path

/**
 * Writes HEIC files through libheif's encoding API, with the kvazaar HEVC encoder built into the
 * development-only libheif (never shipped). Loaded from the folder named by `photopher.heicMakerNativeDir`.
 */
class HeicWriter private constructor() {
    /** What to write besides the picture. */
    class Options(
        /** EXIF orientation written as the container's own rotation and mirroring (`irot`/`imir`). */
        val containerOrientation: Int,
        /** The Exif block, starting at the byte order mark, or null. */
        val exifTiff: ByteArray?,
        /** Bounding box of an embedded thumbnail, or null for none. */
        val thumbnailBox: Int?,
        val quality: Int = 85,
        /** Store the picture as a grid of 512 x 512 tiles, as phones write large photos, instead of one coded image. */
        val grid: Boolean = false,
    )

    /** Encodes [pixels] (stored pixels, alpha ignored) and writes the file at [target]. */
    fun write(pixels: Pixels, options: Options, target: Path) {
        Arena.ofConfined().use { arena ->
            val image = createImage(arena, pixels)
            val context = Libheif.heif_context_alloc()
            var encoder = MemorySegment.NULL
            val encodingOptions = Libheif.heif_encoding_options_alloc()
            try {
                val encoderSlot = arena.allocate(ValueLayout.ADDRESS)
                // With this build the HEVC encoder for the format is kvazaar.
                ok(Libheif.heif_context_get_encoder_for_format(arena, context, Libheif.heif_compression_HEVC(), encoderSlot), "find the HEVC encoder")
                encoder = encoderSlot.get(ValueLayout.ADDRESS, 0)
                ok(Libheif.heif_encoder_set_lossy_quality(arena, encoder, options.quality), "set the quality")
                heif_encoding_options.image_orientation(encodingOptions, options.containerOrientation)

                val handleSlot = arena.allocate(ValueLayout.ADDRESS)
                if (options.grid) encodeGrid(arena, context, encoder, encodingOptions, pixels, handleSlot)
                else ok(Libheif.heif_context_encode_image(arena, context, image, encoder, encodingOptions, handleSlot), "encode the picture")
                val handle = handleSlot.get(ValueLayout.ADDRESS, 0)

                options.thumbnailBox?.let { box ->
                    // Same options, so the thumbnail carries the same rotation as the picture.
                    val thumbSlot = arena.allocate(ValueLayout.ADDRESS)
                    ok(Libheif.heif_context_encode_thumbnail(arena, context, image, handle, encoder, encodingOptions, box, thumbSlot), "encode the thumbnail")
                }
                options.exifTiff?.let { tiff ->
                    val data = arena.allocate(tiff.size.toLong())
                    MemorySegment.copy(tiff, 0, data, ValueLayout.JAVA_BYTE, 0, tiff.size)
                    ok(Libheif.heif_context_add_exif_metadata(arena, context, handle, data, tiff.size), "add the Exif block")
                }
                val name = arena.allocateFrom(target.toAbsolutePath().toString())
                Files.createDirectories(target.toAbsolutePath().parent)
                ok(Libheif.heif_context_write_to_file(arena, context, name), "write the file")
            } finally {
                Libheif.heif_encoding_options_free(encodingOptions)
                if (encoder != MemorySegment.NULL) Libheif.heif_encoder_release(encoder)
                Libheif.heif_context_free(context)
                Libheif.heif_image_release(image)
            }
        }
    }

    /**
     * The picture as a grid of [TILE] x [TILE] tiles with the picture's own size: the grid is made first, then
     * each tile is encoded into it. Tiles past the right and bottom edges repeat the edge pixels.
     */
    private fun encodeGrid(arena: Arena, context: MemorySegment, encoder: MemorySegment, encodingOptions: MemorySegment, pixels: Pixels, handleSlot: MemorySegment) {
        val columns = (pixels.width + TILE - 1) / TILE
        val rows = (pixels.height + TILE - 1) / TILE
        ok(Libheif.heif_context_add_grid_image(arena, context, pixels.width, pixels.height, columns, rows, encodingOptions, handleSlot), "start the grid")
        val handle = handleSlot.get(ValueLayout.ADDRESS, 0)
        for (row in 0 until rows) for (column in 0 until columns) {
            val tile = ByteArray(TILE * TILE * 4)
            for (y in 0 until TILE) for (x in 0 until TILE) {
                val from = (minOf(row * TILE + y, pixels.height - 1) * pixels.width + minOf(column * TILE + x, pixels.width - 1)) * 4
                pixels.rgba.copyInto(tile, (y * TILE + x) * 4, from, from + 4)
            }
            val image = createImage(arena, Pixels(TILE, TILE, tile))
            try {
                ok(Libheif.heif_context_add_image_tile(arena, context, handle, column, row, image, encoder), "encode tile $column,$row")
            } finally {
                Libheif.heif_image_release(image)
            }
        }
    }

    /** An interleaved 8-bit RGB libheif image holding the pixels. */
    private fun createImage(arena: Arena, pixels: Pixels): MemorySegment {
        val slot = arena.allocate(ValueLayout.ADDRESS)
        ok(Libheif.heif_image_create(arena, pixels.width, pixels.height, Libheif.heif_colorspace_RGB(), Libheif.heif_chroma_interleaved_RGB(), slot), "create the image")
        val image = slot.get(ValueLayout.ADDRESS, 0)
        ok(Libheif.heif_image_add_plane(arena, image, Libheif.heif_channel_interleaved(), pixels.width, pixels.height, 8), "add the pixel plane")
        val strideSlot = arena.allocate(ValueLayout.JAVA_LONG)
        val plane = Libheif.heif_image_get_plane2(image, Libheif.heif_channel_interleaved(), strideSlot)
        val stride = strideSlot.get(ValueLayout.JAVA_LONG, 0)
        val target = plane.reinterpret(stride * pixels.height)
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                val from = (y * pixels.width + x) * 4
                val to = y * stride + x * 3L
                target.set(ValueLayout.JAVA_BYTE, to, pixels.rgba[from])
                target.set(ValueLayout.JAVA_BYTE, to + 1, pixels.rgba[from + 1])
                target.set(ValueLayout.JAVA_BYTE, to + 2, pixels.rgba[from + 2])
            }
        }
        return image
    }

    private fun ok(error: MemorySegment, doing: String) {
        check(heif_error.code(error) == Libheif.heif_error_Ok()) { "libheif could not $doing (code ${heif_error.code(error)})" }
    }

    companion object {
        private const val TILE = 512

        /** Loads libde265, kvazaar, then libheif from the maker's own folder and starts libheif. */
        fun load(): HeicWriter {
            val dir = Path.of(requireNotNull(System.getProperty("photopher.heicMakerNativeDir")) { "photopher.heicMakerNativeDir is not set" })
            for (name in listOf("libde265.dll", "kvazaar.dll", "heif.dll")) System.load(dir.resolve(name).toAbsolutePath().toString())
            Arena.ofConfined().use { arena -> check(heif_error.code(Libheif.heif_init(arena, MemorySegment.NULL)) == Libheif.heif_error_Ok()) { "heif_init failed" } }
            return HeicWriter()
        }
    }
}
