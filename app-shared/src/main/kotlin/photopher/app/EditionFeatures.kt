package photopher.app

import photopher.core.concurrency.AppDispatchers
import photopher.core.ports.PhotoAnalyzer
import photopher.data.AppDirs

/**
 * What an edition adds to the shared app. Only analyzers exist so far; search arrives with its
 * own feature.
 */
data class EditionFeatures(val analyzers: List<PhotoAnalyzer>)

/** What an edition's `main` may use to build its [EditionFeatures]: where the files are and the work contexts. */
data class EditionContext(val dirs: AppDirs, val dispatchers: AppDispatchers)
