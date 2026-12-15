package photopher.app.standard

import photopher.app.EditionFeatures
import photopher.app.launchPhotopher

/** The standard edition's entry point: the shared app, with nothing added. */
fun main() = launchPhotopher { EditionFeatures(analyzers = emptyList()) }
