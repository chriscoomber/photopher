package photopher.build

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty

/**
 * What the edition build checks look at. The edition plugin points these at the real build; the
 * TestKit fixtures point them at tiny files.
 */
abstract class EditionChecksExtension {
    /** `standard` or `ai`. */
    abstract val edition: Property<String>
    abstract val partsFile: RegularFileProperty
    abstract val allowedSpdxFile: RegularFileProperty
    abstract val normalizerFile: RegularFileProperty

    /** gradle-license-report's JSON output. */
    abstract val licenceReportFile: RegularFileProperty

    /** `build/bundled-files`: the `common` and `windows` folders as prepared for packaging. */
    abstract val bundledFilesDir: DirectoryProperty

    /** The edition's own project output, searched for image resources. */
    abstract val ownClasspath: ConfigurableFileCollection

    /** The edition's runtime classpath, searched for model files. */
    abstract val runtimeClasspath: ConfigurableFileCollection
    /** Gradle project paths on the runtime classpath. */
    abstract val classpathProjectPaths: SetProperty<String>
    /** Groups of the external artifacts on the runtime classpath. */
    abstract val classpathArtifactGroups: SetProperty<String>

    /** Every request for a Skiko module on the runtime classpath. */
    abstract val skikoRequests: ListProperty<SkikoRequest>

    /** The one Skiko version the build pins (the version catalog's `skiko`). */
    abstract val pinnedSkikoVersion: Property<String>

    /** Where `writeThirdPartyNotice` puts the notice. */
    abstract val noticeFile: RegularFileProperty
}
