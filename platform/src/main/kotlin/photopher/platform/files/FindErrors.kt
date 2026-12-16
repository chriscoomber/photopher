package photopher.platform.files

import photopher.core.files.ListResult

/** What the listed folder itself turned out to be, when FindFirstFileExW fails. */
internal enum class FolderState { IS_FOLDER, MISSING, NOT_A_FOLDER, UNKNOWN }

/** Maps a failed FindFirstFileExW to a listing result. */
internal object FindErrors {
    const val FILE_NOT_FOUND = 2
    const val PATH_NOT_FOUND = 3
    const val ACCESS_DENIED = 5
    const val NO_MORE_FILES = 18
    const val DIRECTORY = 267

    /** [folder] matters only for code 2: an empty drive root has no dot entries, so "not found" can mean "empty". */
    fun listResultFor(errorCode: Int, folder: FolderState): ListResult = when (errorCode) {
        FILE_NOT_FOUND -> when (folder) {
            FolderState.IS_FOLDER -> ListResult.Listed(emptyList())
            FolderState.MISSING -> ListResult.Absent
            FolderState.NOT_A_FOLDER -> ListResult.Failed("not a folder")
            FolderState.UNKNOWN -> ListResult.Failed("could not list (code 2)")
        }
        PATH_NOT_FOUND -> ListResult.Absent
        ACCESS_DENIED -> ListResult.NotAllowed
        DIRECTORY -> ListResult.Failed("not a folder")
        else -> ListResult.Failed("could not list (code $errorCode)")
    }
}
