import photopher.build.JextractTask

/*
 * Reading details, decoding, HEIC and making previews. HEIC is decoded through Java 25's foreign function
 * API; its bindings are generated from libheif's header by jextract (never checked in).
 * The `fixtureMaker` source set is a development-only tool that draws and encodes the test and
 * sample images; it is on no shipped classpath.
 */
plugins { id("photopher.kotlin-jvm") }

dependencies {
    api(project(":core"))
    implementation(libs.metadata.extractor)
    implementation(libs.skiko.awt)
    implementation(libs.coroutines.core)
    testImplementation(libs.skiko.awt.runtime.windows.x64)
}

@Suppress("UNCHECKED_CAST")
val heifInstalled = rootProject.extra["heifInstalled"] as Provider<Directory>

@Suppress("UNCHECKED_CAST")
val heicMakerInstalled = rootProject.extra["heicMakerInstalled"] as Provider<Directory>

@Suppress("UNCHECKED_CAST")
val buildCacheDir = rootProject.extra["buildCacheDir"] as Provider<Directory>

// Only these libheif entry points are generated: the decode path, plus the two "is there an encoder" checks.
val decodeFunctions = listOf(
    "heif_init", "heif_context_alloc", "heif_context_free", "heif_context_set_max_decoding_threads",
    "heif_context_read_from_memory_without_copy", "heif_context_get_primary_image_handle",
    "heif_image_handle_release", "heif_image_handle_get_number_of_thumbnails",
    "heif_image_handle_get_list_of_thumbnail_IDs", "heif_image_handle_get_thumbnail",
    "heif_image_handle_get_width", "heif_image_handle_get_height", "heif_decode_image",
    "heif_image_get_primary_width", "heif_image_get_primary_height",
    // The non-deprecated form of heif_image_get_plane_readonly in the pinned libheif.
    "heif_image_get_plane_readonly2", "heif_image_release",
    "heif_have_decoder_for_format", "heif_have_encoder_for_format",
    // For the build test that proves no HEVC encoder is bundled.
    "heif_get_encoder_descriptors",
)
val decodeConstants = listOf(
    "heif_error_Ok", "heif_colorspace_RGB", "heif_chroma_interleaved_RGBA", "heif_channel_interleaved",
    "heif_compression_HEVC",
)

val jextractFallback = buildCacheDir.map { it.dir("tools/jextract").asFile.absolutePath }

val generateHeifBindings = tasks.register<JextractTask>("generateHeifBindings") {
    description = "Generates the Java bindings for the shipped libheif (jextract)."
    headerFile.set(heifInstalled.map { it.file("include/libheif/heif.h") })
    includeDir.set(heifInstalled.map { it.dir("include") })
    targetPackage.set("photopher.media.heif.bindings")
    headerClassName.set("Libheif")
    functions.set(decodeFunctions)
    structs.set(listOf("heif_error"))
    constants.set(decodeConstants)
    fallbackHome.set(jextractFallback)
    outputDir.set(layout.buildDirectory.dir("generated/jextract"))
}

sourceSets.main { java.srcDir(generateHeifBindings.map { it.outputDir }) }
tasks.named("compileJava") { dependsOn(generateHeifBindings) }
tasks.named("compileKotlin") { dependsOn(generateHeifBindings) }

// Fixture and SOURCES.md files are read by tests as test resources; the notes are not test inputs.
sourceSets.named("integrationTest") { resources.srcDir("src/test/resources") }
// The integration tests reuse the unit tests' helpers (pixel checks, pictures made with Skia).
dependencies { "integrationTestImplementation"(sourceSets.test.get().output) }
tasks.withType<ProcessResources>().matching { it.name.endsWith("TestResources") }.configureEach { exclude("**/SOURCES.md") }

// ---- Development-only fixture maker (never shipped, never on a test classpath) ----

val fixtureMaker = sourceSets.create("fixtureMaker")

dependencies {
    "fixtureMakerImplementation"(sourceSets.main.get().output)
    "fixtureMakerImplementation"(project(":core"))
    "fixtureMakerImplementation"(libs.skiko.awt)
    "fixtureMakerRuntimeOnly"(libs.skiko.awt.runtime.windows.x64)
    "fixtureMakerImplementation"(libs.coroutines.core)
    // The HEIC template is drawn with the same texture as the generated photos, and checked with the generator's own patcher.
    "fixtureMakerImplementation"(project(":tools:photo-texture"))
    "fixtureMakerImplementation"(project(":tools:perf-dataset"))
    "fixtureMakerImplementation"(libs.metadata.extractor)
}

val generateHeicMakerBindings = tasks.register<JextractTask>("generateHeicMakerBindings") {
    description = "Development only: generates the Java bindings for libheif's encoder, from the heic-maker build."
    headerFile.set(heicMakerInstalled.map { it.file("include/libheif/heif.h") })
    includeDir.set(heicMakerInstalled.map { it.dir("include") })
    targetPackage.set("photopher.media.fixtures.heif.bindings")
    headerClassName.set("Libheif")
    functions.set(
        decodeFunctions + listOf(
            "heif_context_get_encoder_for_format", "heif_encoder_set_lossy_quality", "heif_encoder_release",
            "heif_image_create", "heif_image_add_plane", "heif_image_get_plane2",
            "heif_encoding_options_alloc", "heif_encoding_options_free", "heif_context_encode_image",
            "heif_context_encode_thumbnail", "heif_context_add_exif_metadata", "heif_context_write_to_file",
            "heif_context_add_grid_image", "heif_context_add_image_tile",
        ),
    )
    structs.set(
        listOf(
            "heif_error", "heif_encoding_options", "heif_color_conversion_options", "heif_color_profile_nclx",
            "heif_unci_image_parameters",
        ),
    )
    constants.set(
        decodeConstants + listOf(
            "heif_chroma_interleaved_RGB",
            "heif_orientation_normal", "heif_orientation_flip_horizontally", "heif_orientation_rotate_180",
            "heif_orientation_flip_vertically", "heif_orientation_rotate_90_cw_then_flip_horizontally",
            "heif_orientation_rotate_90_cw", "heif_orientation_rotate_90_cw_then_flip_vertically",
            "heif_orientation_rotate_270_cw",
        ),
    )
    fallbackHome.set(jextractFallback)
    outputDir.set(layout.buildDirectory.dir("generated/jextract-maker"))
}
fixtureMaker.java.srcDir(generateHeicMakerBindings.map { it.outputDir })
tasks.named("compileFixtureMakerJava") { dependsOn(generateHeicMakerBindings) }
tasks.named("compileFixtureMakerKotlin") { dependsOn(generateHeicMakerBindings) }

tasks.register<JavaExec>("makeFixtures") {
    description = "Development only, run by hand: draws and writes the committed test fixtures and the two sample photos."
    group = "fixtures"
    classpath = fixtureMaker.runtimeClasspath
    mainClass.set("photopher.media.fixtures.MakeFixturesKt")
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    // libheif with the kvazaar encoder, from its own cache folder; nothing shipped or tested reads it.
    val makerBin = heicMakerInstalled.map { it.dir("bin").asFile.absolutePath }
    jvmArgumentProviders += CommandLineArgumentProvider { listOf("-Dphotopher.heicMakerNativeDir=${makerBin.get()}") }
    args(
        layout.projectDirectory.dir("src/test/resources/fixtures").asFile.absolutePath,
        rootProject.layout.projectDirectory.dir("app-shared/src/main/resources/photopher/app/skeleton/samples").asFile.absolutePath,
    )
}

tasks.register<JavaExec>("makeHeicTemplate") {
    description = "Development only, run by hand: makes the HEIC template the performance library copies, and checks it."
    group = "fixtures"
    classpath = fixtureMaker.runtimeClasspath
    mainClass.set("photopher.media.fixtures.MakeHeicTemplateKt")
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    val makerBin = heicMakerInstalled.map { it.dir("bin").asFile.absolutePath }
    jvmArgumentProviders += CommandLineArgumentProvider { listOf("-Dphotopher.heicMakerNativeDir=${makerBin.get()}") }
    args(rootProject.layout.projectDirectory.dir("tools/perf-dataset/src/main/resources/photopher/tools/perfdata").asFile.absolutePath)
}
