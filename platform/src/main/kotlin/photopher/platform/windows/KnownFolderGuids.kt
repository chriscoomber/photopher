package photopher.platform.windows

/** The Windows known-folder IDs the first-run screen asks for, as numeric fields. */
internal object KnownFolderGuids {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    /** `{33E28130-4E1E-4676-835A-98395C3BC3BB}` */
    val PICTURES = Guid(0x33E28130, 0x4E1E, 0x4676, bytes(0x83, 0x5A, 0x98, 0x39, 0x5C, 0x3B, 0xC3, 0xBB))

    /** `{B4BFCC3A-DB2C-424C-B029-7FE99A87C641}` */
    val DESKTOP = Guid(0xB4BFCC3A.toInt(), 0xDB2C.toShort(), 0x424C, bytes(0xB0, 0x29, 0x7F, 0xE9, 0x9A, 0x87, 0xC6, 0x41))

    /** `{374DE290-123F-4565-9164-39C4925E467B}` */
    val DOWNLOADS = Guid(0x374DE290, 0x123F, 0x4565, bytes(0x91, 0x64, 0x39, 0xC4, 0x92, 0x5E, 0x46, 0x7B))
}
