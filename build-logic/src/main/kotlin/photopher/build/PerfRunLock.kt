package photopher.build

import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters

/**
 * Holds nothing; registered with `maxParallelUsages = 1` so Gradle never runs two timing tasks at once, even with
 * `--parallel` (two runs at the same time would measure each other).
 */
abstract class PerfRunLock : BuildService<BuildServiceParameters.None>
