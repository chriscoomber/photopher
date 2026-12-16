package photopher.media.fixtures

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import photopher.core.ports.MetadataResult
import photopher.media.fixtures.heif.bindings.Libheif
import photopher.media.fixtures.heif.bindings.heif_error
import photopher.media.metadata.ExifMetadataReader
import photopher.tools.perfdata.heic.HeicExifPatcher
import photopher.tools.perfdata.heic.LocateResult
import photopher.tools.texture.PhotoTexture
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Development-only tool, run by hand with `.\gradlew :media:makeHeicTemplate`: makes the HEIC file the
 * performance library copies (with its date, make and model patched in place), writes the note beside it and
 * checks the result. Never shipped. Argument: the folder the template is written to.
 */
fun main(args: Array<String>) {
    require(args.size == 1) { "Usage: MakeHeicTemplate <folder>" }
    val folder = Path.of(args[0])
    val details = RecordedDetails(LocalDateTime.of(2024, 1, 1, 12, 0, 0), "Photopher Template Camera Maker", "Photopher Template Phone Model.", orientation = null)
    val writer = HeicWriter.load()
    val picture = PhotoTexture.draw(4032, 3024, 20261215).use { Pictures.pixelsOf(it) }
    val target = folder.resolve("heic-template.heic")
    Files.createDirectories(folder)
    writer.write(picture, HeicWriter.Options(containerOrientation = 1, exifTiff = ExifBlock.tiff(details), thumbnailBox = 320, grid = true, quality = 50), target)
    val bytes = Files.readAllBytes(target)
    println("wrote $target (${bytes.size} bytes)")

    val thumbnail = thumbnailShortSide(bytes)
    check(thumbnail >= 240) { "The embedded thumbnail's short side is $thumbnail; it must be at least 240" }
    println("check: embedded thumbnail short side $thumbnail")

    val located = HeicExifPatcher.locate(bytes)
    check(located is LocateResult.Found) { "The patcher cannot find the Exif fields: $located" }
    val lengths = listOf(located.fields.dateTimeOriginal.length, located.fields.make.length, located.fields.model.length)
    check(lengths == listOf(20, 32, 32)) { "The Exif fields have lengths $lengths, not 20, 32 and 32" }
    println("check: patcher finds date, make and model with lengths $lengths")

    val read = runBlocking { ExifMetadataReader(Dispatchers.Default).read(bytes) }
    check(read is MetadataResult.Read) { "The metadata reader cannot read the template: $read" }
    check(read.details.takenAt == details.takenAt && read.details.camera.make == details.make && read.details.camera.model == details.model) {
        "The metadata reader read ${read.details}"
    }
    println("check: metadata reader reads ${read.details.takenAt}, ${read.details.camera.make}, ${read.details.camera.model}")

    Files.writeString(
        folder.resolve("SOURCES.md"),
        """
        # HEIC template

        `heic-template.heic` is the file the performance test library copies, with its date, make and model
        rewritten in place. It was made by the project with the fixture maker (`:media:makeHeicTemplate`),
        from a picture drawn by the project's own texture code, so no one else's picture is in it. Licence: MIT,
        like the rest of the project.

        - Made on ${LocalDate.now()}.
        - Picture: 4032 x 3024, stored as a grid of 512 x 512 tiles (as phones store large photos).
        - Encoded at quality 50: the texture is noisy, and quality 85 gave 7.8 MB, far more than a phone photo.
        - Embedded thumbnail: bounding box 320 (short side $thumbnail).
        - Exif: DateTimeOriginal 2024-01-01 12:00:00, Make "${details.make}", Model "${details.model}"; no orientation, no XMP.

        Making it again changes the file, so it also needs a new generator version.
        """.trimIndent() + "\n",
    )
}

/** The short side of the first embedded thumbnail, read with the maker's own libheif. */
private fun thumbnailShortSide(bytes: ByteArray): Int =
    Arena.ofConfined().use { arena ->
        fun ok(error: MemorySegment, doing: String) = check(heif_error.code(error) == Libheif.heif_error_Ok()) { "libheif could not $doing" }
        val memory = arena.allocate(bytes.size.toLong())
        MemorySegment.copy(bytes, 0, memory, ValueLayout.JAVA_BYTE, 0, bytes.size)
        val context = Libheif.heif_context_alloc()
        try {
            ok(Libheif.heif_context_read_from_memory_without_copy(arena, context, memory, bytes.size.toLong(), MemorySegment.NULL), "read the template")
            val primarySlot = arena.allocate(ValueLayout.ADDRESS)
            ok(Libheif.heif_context_get_primary_image_handle(arena, context, primarySlot), "get the picture")
            val primary = primarySlot.get(ValueLayout.ADDRESS, 0)
            val ids = arena.allocate(ValueLayout.JAVA_INT, 4)
            check(Libheif.heif_image_handle_get_list_of_thumbnail_IDs(primary, ids, 4) >= 1) { "The template has no embedded thumbnail" }
            val thumbSlot = arena.allocate(ValueLayout.ADDRESS)
            ok(Libheif.heif_image_handle_get_thumbnail(arena, primary, ids.get(ValueLayout.JAVA_INT, 0), thumbSlot), "get the thumbnail")
            val thumb = thumbSlot.get(ValueLayout.ADDRESS, 0)
            minOf(Libheif.heif_image_handle_get_width(thumb), Libheif.heif_image_handle_get_height(thumb))
        } finally {
            Libheif.heif_context_free(context)
        }
    }
