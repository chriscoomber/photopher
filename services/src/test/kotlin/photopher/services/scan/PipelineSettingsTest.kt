package photopher.services.scan

import kotlin.test.Test
import kotlin.test.assertEquals

class PipelineSettingsTest {
    @Test
    fun `the bound on files held is readers plus processors times one more than the queue per processor`() {
        assertEquals(8 + 3 * (1 + 2), PipelineSettings(previewEdgePx = 240, readers = 8, processors = 3, bytesQueuedPerProcessor = 2).maxFilesHeld)
        assertEquals(17, PipelineSettings(processors = 3, previewEdgePx = 240).maxFilesHeld)
    }
}
