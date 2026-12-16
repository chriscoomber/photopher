package photopher.app.ai.perf

import photopher.app.ai.aiEditionFeatures
import photopher.tools.perfreport.Edition
import photopher.tools.perfreport.runPerfReport
import kotlin.system.exitProcess

/** The AI edition's timing report: the edition's own analyzers. */
fun main(args: Array<String>) {
    exitProcess(runPerfReport(args, Edition.AI, ::aiEditionFeatures))
}
