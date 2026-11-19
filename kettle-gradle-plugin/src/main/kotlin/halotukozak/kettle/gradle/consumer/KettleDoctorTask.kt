package halotukozak.kettle.gradle.consumer

import halotukozak.kettle.consumer.support.KettleDoctorReport
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask

/**
 * Prints [KettleDoctorReport] for the compile and runtime classpaths -- reads live classpath and cache
 * state, so it is untracked. Never resolves a `halotukozak.kettle.derived=true` view, so the Kettle artifact
 * transform never runs.
 */
@UntrackedTask(because = "reports live classpath and cache state")
internal abstract class KettleDoctorTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.ABSOLUTE)
    public abstract val compileEntries: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.ABSOLUTE)
    public abstract val runtimeEntries: ConfigurableFileCollection

    @get:Input
    public abstract val kettleVersion: Property<String>

    @get:Input
    public abstract val scalaVersion: Property<String>

    @TaskAction
    public fun report() {
        printReport("compile", compileEntries)
        printReport("runtime", runtimeEntries)
    }

    // Gradle keeps its own @CacheableTransform cache, not inspectable without resolving the transform --
    // cache = null renders every substitute row cache=TOOL_MANAGED.
    private fun printReport(scope: String, entries: ConfigurableFileCollection) {
        logger.lifecycle(
            KettleDoctorReport.report(
                "gradle",
                scope,
                entries.files.toList(),
                kettleVersion.get(),
                scalaVersion.get(),
                null,
            ),
        )
    }
}
