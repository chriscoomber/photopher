package photopher.app

import java.nio.file.Path

/**
 * Tells the libraries that load their own native code where the app's copies are, so none of them
 * unpacks a copy into the temporary folder.
 */
object NativeLibraryPaths {
    /**
     * Sets the library path properties, in this order. It must run before any of those libraries
     * loads; nothing before it in start-up loads a native library. Not thread-safe by itself:
     * call it once, from the start-up thread.
     *
     * @param setProperty where the properties go; tests pass their own, production uses [System.setProperty]
     */
    fun configure(nativeDir: Path, setProperty: (String, String) -> Unit = System::setProperty) {
        val folder = nativeDir.toString()
        setProperty("org.sqlite.lib.path", folder)
        setProperty("org.sqlite.lib.name", "sqlitejdbc.dll")
        setProperty("onnxruntime.native.path", folder)
        setProperty("jna.boot.library.path", folder)
        // JNA (under the folder picker) loads its native part from here and never unpacks a copy to the temp folder.
        setProperty("jna.nounpack", "true")
    }
}
