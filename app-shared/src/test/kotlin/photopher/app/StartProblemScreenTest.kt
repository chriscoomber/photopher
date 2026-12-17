package photopher.app

import photopher.app.start.StartProblem
import photopher.app.start.reason
import photopher.ui.strings.Res
import photopher.ui.strings.start_app_data
import photopher.ui.strings.start_app_data_not_writable
import photopher.ui.strings.start_bundled_files
import photopher.ui.strings.start_catalog
import photopher.ui.strings.start_heic
import photopher.ui.strings.start_previews
import kotlin.test.Test
import kotlin.test.assertEquals

class StartProblemScreenTest {
    @Test
    fun `each start problem gives its own plain reason`() {
        assertEquals(Res.string.start_app_data, StartProblem.AppDataNotFound("x").reason())
        assertEquals(Res.string.start_app_data_not_writable, StartProblem.AppDataNotWritable("x").reason())
        assertEquals(Res.string.start_bundled_files, StartProblem.BundledFilesNotFound.reason())
        assertEquals(Res.string.start_catalog, StartProblem.CatalogUnusable("x").reason())
        assertEquals(Res.string.start_previews, StartProblem.PreviewsUnusable("x").reason())
        assertEquals(Res.string.start_heic, StartProblem.HeicDecoderUnavailable("x").reason())
    }
}
