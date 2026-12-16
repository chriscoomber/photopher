package photopher.app.standard.perf

import photopher.app.EditionFeatures
import photopher.tools.perfreport.Edition
import photopher.tools.perfreport.runPerfReport
import kotlin.system.exitProcess

/** The standard edition's timing report: no extra features. */
fun main(args: Array<String>) {
    exitProcess(runPerfReport(args, Edition.STANDARD) { EditionFeatures(emptyList()) })
}
