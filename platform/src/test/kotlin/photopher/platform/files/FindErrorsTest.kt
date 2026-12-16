package photopher.platform.files

import photopher.core.files.ListResult
import kotlin.test.Test
import kotlin.test.assertEquals

class FindErrorsTest {
    @Test
    fun `file not found on an existing folder is an empty listing`() {
        assertEquals(ListResult.Listed(emptyList()), FindErrors.listResultFor(2, FolderState.IS_FOLDER))
    }

    @Test
    fun `file not found on a missing folder is absent`() {
        assertEquals(ListResult.Absent, FindErrors.listResultFor(2, FolderState.MISSING))
    }

    @Test
    fun `file not found on a file is a failure saying it is not a folder`() {
        assertEquals(ListResult.Failed("not a folder"), FindErrors.listResultFor(2, FolderState.NOT_A_FOLDER))
    }

    @Test
    fun `path not found is absent`() {
        assertEquals(ListResult.Absent, FindErrors.listResultFor(3, FolderState.UNKNOWN))
    }

    @Test
    fun `access denied is not allowed`() {
        assertEquals(ListResult.NotAllowed, FindErrors.listResultFor(5, FolderState.IS_FOLDER))
    }

    @Test
    fun `not a directory is a failure saying it is not a folder`() {
        assertEquals(ListResult.Failed("not a folder"), FindErrors.listResultFor(267, FolderState.UNKNOWN))
    }

    @Test
    fun `any other code is a failure naming the code`() {
        assertEquals(ListResult.Failed("could not list (code 32)"), FindErrors.listResultFor(32, FolderState.UNKNOWN))
        assertEquals(ListResult.Failed("could not list (code 2)"), FindErrors.listResultFor(2, FolderState.UNKNOWN))
    }
}
