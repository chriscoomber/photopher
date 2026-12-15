/*
 * Native libraries the app loads from its own folder (root project).
 *
 * Built so far: the SQLite library, taken out of the pinned sqlite-jdbc jar. The libheif and
 * libde265 build (vcpkg), the AI edition's ONNX Runtime files and the model check are added to this
 * plugin by the HEIC and AI parts of the build.
 */
plugins {
    id("lifecycle-base")
}

val libs = the<VersionCatalogsExtension>().named("libs")

// A detached configuration, so the extracted DLL always matches the sqlite-jdbc jar the modules use.
val sqliteJdbcJar = configurations.detachedConfiguration(
    dependencies.create(libs.findLibrary("sqlite-jdbc").get().get()),
).apply { isTransitive = false }

tasks.register<Sync>("prepareNativesStandard") {
    description = "Collects the native libraries every edition ships into build/natives/standard."
    into(layout.buildDirectory.dir("natives/standard"))
    from(provider { zipTree(sqliteJdbcJar.singleFile) }) {
        include("org/sqlite/native/Windows/x86_64/sqlitejdbc.dll")
        eachFile { path = name } // flatten
        includeEmptyDirs = false
    }
}
