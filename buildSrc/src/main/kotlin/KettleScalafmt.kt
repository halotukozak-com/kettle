import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.FileSystems
import javax.inject.Inject
import kotlin.io.path.invariantSeparatorsPathString

private const val SCALAFMT_CONFIG = ".scalafmt.conf"
private const val SCALAFMT_MAIN_CLASS = "org.scalafmt.cli.Cli"
private val versionLine = Regex("""(?m)^\s*version\s*=\s*"([^"]+)"""")
private val unformattedDirectories = setOf(".planning", ".claude", ".gradle", "build", "target", "out")

/** The scalafmt version pinned by `version = "..."` in the contents of a `.scalafmt.conf`. */
fun scalafmtVersion(config: String): String =
    requireNotNull(versionLine.find(config)) { "$SCALAFMT_CONFIG has no version = \"...\" line" }.groupValues[1]

/**
 * Whether a `/`-separated path relative to the repository root is a hand-written Scala source. Test fixtures
 * (`src/test/resources`: compiler input and expected outputs whose text tests compare), planning notes and build
 * output are not.
 */
fun isScalafmtSource(relativePath: String): Boolean {
    val segments = relativePath.split('/')
    val inFixtures = segments.windowed(3).any { it == listOf("src", "test", "resources") }
    return relativePath.endsWith(".scala") && !inFixtures && segments.none { it in unformattedDirectories }
}

abstract class ScalafmtTask : DefaultTask() {
    @get:Classpath
    abstract val scalafmtClasspath: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val config: ConfigurableFileCollection

    /** Glob patterns, relative to the repository root, that narrow the run; the whole source set when empty. */
    @get:Input
    abstract val onlyPaths: ListProperty<String>

    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:Inject
    protected abstract val execOperations: ExecOperations

    protected fun sourceFiles(): List<File> {
        val root = rootDirectory.get().asFile.toPath()
        val matchers = onlyPaths.get().map { FileSystems.getDefault().getPathMatcher("glob:$it") }
        val selected = sources.files
            .filter { file ->
                val relative = root.relativize(file.toPath())
                isScalafmtSource(relative.invariantSeparatorsPathString) &&
                    (matchers.isEmpty() || matchers.any { it.matches(relative) })
            }.sorted()
        if (selected.isEmpty()) throw GradleException("scalafmt: the formatted source set is empty")
        return selected
    }

    /** Runs the scalafmt CLI over [files], with absolute paths so the `fileOverride` globs of the config match. */
    protected fun runScalafmt(files: List<File>, vararg options: String): Pair<Int, String> {
        val output = ByteArrayOutputStream()
        val result = execOperations.javaexec {
            classpath(scalafmtClasspath)
            mainClass.set(SCALAFMT_MAIN_CLASS)
            workingDir = rootDirectory.get().asFile
            args(listOf("--config", config.singleFile.absolutePath, "--non-interactive") + options)
            args(files.map(File::getAbsolutePath))
            standardOutput = output
            errorOutput = output
            isIgnoreExitValue = true
        }
        return result.exitValue to output.toString(Charsets.UTF_8)
    }
}

@CacheableTask
abstract class ScalafmtCheckTask : ScalafmtTask() {
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val files = sourceFiles()
        val (exitValue, output) = runScalafmt(files, "--check")
        report.get().asFile.apply {
            parentFile.mkdirs()
            writeText(output)
        }
        if (exitValue != 0) {
            logger.lifecycle(output)
            throw GradleException(
                "scalafmt: some of ${files.size} files are not formatted. Fix with ./gradlew scalafmtFormat.",
            )
        }
        logger.lifecycle("scalafmt: checked ${files.size} files")
    }
}

@UntrackedTask(because = "rewrites sources in place")
abstract class ScalafmtFormatTask : ScalafmtTask() {
    @TaskAction
    fun format() {
        val files = sourceFiles()
        val (exitValue, output) = runScalafmt(files)
        if (exitValue != 0) throw GradleException("scalafmt failed:\n$output")
        logger.lifecycle("scalafmt: formatted ${files.size} files")
    }
}

fun registerScalafmtTasks(project: Project) = with(project) {
    val configFile = layout.projectDirectory.file(SCALAFMT_CONFIG)
    val version = scalafmtVersion(configFile.asFile.readText())
    // The CLI and its dependencies come from Maven Central; the version is the one the config file itself pins.
    val scalafmtCli = resolvableProbe("scalafmtCli")
    dependencies.add(scalafmtCli.name, "org.scalameta:scalafmt-cli_2.13:$version")

    val scalaSources = fileTree(layout.projectDirectory) {
        include("*/src/**/*.scala", "examples/**/*.scala")
        exclude("**/build/**", "**/.gradle/**", "**/target/**", "**/out/**")
    }

    val pathFilter = providers
        .gradleProperty("kettle.scalafmtPaths")
        .map { value -> value.split(',').map(String::trim).filter(String::isNotEmpty) }
        .orElse(emptyList())

    tasks.withType<ScalafmtTask>().configureEach {
        onlyPaths.set(pathFilter)
        group = "verification"
        scalafmtClasspath.from(scalafmtCli)
        sources.from(scalaSources)
        config.from(configFile)
        rootDirectory.set(layout.projectDirectory)
    }

    tasks.register<ScalafmtCheckTask>("scalafmtCheck") {
        description = "Checks the hand-written Scala sources against $SCALAFMT_CONFIG."
        report.set(layout.buildDirectory.file("reports/scalafmt/scalafmt.txt"))
    }
    tasks.register<ScalafmtFormatTask>("scalafmtFormat") {
        description = "Rewrites the hand-written Scala sources in place with scalafmt."
    }
}
