import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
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
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.FileSystems
import java.nio.file.Path
import javax.inject.Inject
import kotlin.io.path.invariantSeparatorsPathString

private const val UNPARSEABLE_LIST_PATH = "config/ktlint/unparseable.txt"
private const val BASELINE_PATH = "config/ktlint/baseline.xml"
private const val MAX_ARGUMENT_CHARACTERS = 60_000
private val baselineFileEntry = Regex("""[ \t]*<file name="[^"]*">.*?</file>""", RegexOption.DOT_MATCHES_ALL)
private val findingLine =Regex("""^(.+?):\d+:\d+: (.*)$""")
private val unparseableFinding = Regex("""^(.+?):\d+:\d+: Not a valid Kotlin file""")

/** One ktlint invocation's combined result over every chunk of the file list. */
class KtlintRun(
    val stdout: String,
    val stderr: String,
    val crashed: Boolean
) {
    val findings: List<String> = stdout.lines().filter { findingLine.matches(it) }
    val unparseable: List<String> = findings.mapNotNull { unparseableFinding.find(it)?.groupValues?.get(1) }
    val violations: List<String> = findings.filterNot { unparseableFinding.containsMatchIn(it) }
}

abstract class KtlintTask : DefaultTask() {
    @get:Classpath
    abstract val ktlintClasspath: ConfigurableFileCollection

    @get:Input
    abstract val mainClass: Property<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val editorConfig: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val unparseableList: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val baseline: ConfigurableFileCollection

    @get:Input
    abstract val onlyPaths: ListProperty<String>

    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:Inject
    protected abstract val execOperations: ExecOperations

    protected fun rootFile(): File = rootDirectory.get().asFile

    protected fun relativePath(file: File): String =
        rootFile().toPath().relativize(file.toPath()).invariantSeparatorsPathString

    protected fun allSourcePaths(): List<String> = sources.files.map(::relativePath).sorted()

    protected fun listedUnparseable(): List<String> = unparseableList.files
        .singleOrNull()
        ?.takeIf { it.isFile }
        ?.readLines()
        ?.map(String::trim)
        ?.filter { it.isNotEmpty() }
        .orEmpty()

    /** Source paths selected by the optional path filter; the whole source set when none is given. */
    protected fun selectedSourcePaths(): List<String> {
        val all = allSourcePaths()
        val patterns = onlyPaths.get()
        if (patterns.isEmpty()) return all
        val matchers = patterns.map { FileSystems.getDefault().getPathMatcher("glob:$it") }
        return all.filter { path -> matchers.any { it.matches(Path.of(path)) } }
    }

    protected fun existingBaseline(): File? = baseline.files.singleOrNull()?.takeIf { it.isFile }

    protected fun runKtlint(paths: List<String>, vararg options: String): KtlintRun {
        val stdout = StringBuilder()
        val stderr = StringBuilder()
        var crashed = false
        for (chunk in chunked(paths)) {
            val out = ByteArrayOutputStream()
            val err = ByteArrayOutputStream()
            val result = execOperations.javaexec {
                classpath(ktlintClasspath)
                mainClass.set(this@KtlintTask.mainClass)
                workingDir = rootFile()
                args(listOf("--relative", "--reporter=plain") + options + chunk)
                standardOutput = out
                errorOutput = err
                isIgnoreExitValue = true
            }
            stdout.append(out.toString(Charsets.UTF_8))
            stderr.append(err.toString(Charsets.UTF_8))
            val produced = out.toString(Charsets.UTF_8).lines().any { findingLine.matches(it) }
            if (result.exitValue != 0 && !produced && "--format" !in options) crashed = true
        }
        return KtlintRun(stdout.toString(), stderr.toString(), crashed)
    }

    protected fun chunked(paths: List<String>): List<List<String>> {
        val chunks = mutableListOf<MutableList<String>>()
        var size = 0
        for (path in paths) {
            if (chunks.isEmpty() || size + path.length > MAX_ARGUMENT_CHARACTERS) {
                chunks += mutableListOf<String>()
                size = 0
            }
            chunks.last() += path
            size += path.length + 1
        }
        return chunks
    }

    protected fun requireNonEmpty(paths: List<String>) {
        if (paths.isEmpty()) throw GradleException("ktlint: the checked source set is empty")
    }

    protected fun failIfCrashed(run: KtlintRun) {
        if (run.crashed) throw GradleException("ktlint failed without reporting findings:\n${run.stderr}")
    }
}

@CacheableTask
abstract class KtlintCheckTask : KtlintTask() {
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val listed = listedUnparseable()
        val checked = selectedSourcePaths().filterNot { it in listed }
        requireNonEmpty(checked)

        val lint = runKtlint(checked, *baselineOption())
        failIfCrashed(lint)

        val problems = mutableListOf<String>()
        lint.unparseable.forEach { problems += "Not a valid Kotlin file, not in $UNPARSEABLE_LIST_PATH: $it" }
        problems += staleListEntries(listed)

        val summary = "ktlint: checked ${checked.size} files, excluded ${listed.size} unparseable files " +
            "($UNPARSEABLE_LIST_PATH)"
        report.get().asFile.apply {
            parentFile.mkdirs()
            writeText(lint.stdout + problems.joinToString("\n", postfix = "\n") + summary + "\n")
        }

        if (lint.violations.isNotEmpty()) logger.lifecycle(lint.violations.joinToString("\n"))
        problems.forEach { logger.lifecycle(it) }
        logger.lifecycle(summary)
        if (lint.violations.isNotEmpty() || problems.isNotEmpty()) {
            val files = lint.violations
                .mapNotNull { findingLine.find(it)?.groupValues?.get(1) }
                .toSet()
                .size
            throw GradleException(
                "ktlint: ${lint.violations.size} violations in $files files, ${problems.size} unparseable-list " +
                    "problems. Fix style with ./gradlew ktlintFormat; refresh $UNPARSEABLE_LIST_PATH with " +
                    "./gradlew ktlintUnparseableList.",
            )
        }
    }

    private fun staleListEntries(listed: List<String>): List<String> {
        if (listed.isEmpty()) return emptyList()
        val existing = listed.filter { File(rootFile(), it).isFile }
        val stale = (listed - existing.toSet()).map { "missing: $it (listed in $UNPARSEABLE_LIST_PATH)" }
        val unparseableNow = runKtlint(existing).also(::failIfCrashed).unparseable.toSet()
        return stale + existing.filterNot { it in unparseableNow }.map { "now parses: $it" }
    }

    private fun baselineOption(): Array<String> =
        existingBaseline()?.let { arrayOf("--baseline=${it.absolutePath}") } ?: emptyArray()
}

@UntrackedTask(because = "rewrites sources in place")
abstract class KtlintFormatTask : KtlintTask() {
    @TaskAction
    fun format() {
        val listed = listedUnparseable()
        val checked = selectedSourcePaths().filterNot { it in listed }
        requireNonEmpty(checked)
        val run = runKtlint(checked, "--format")
        if (run.violations.isNotEmpty()) logger.lifecycle(run.violations.joinToString("\n"))
        logger.lifecycle(
            "ktlint: formatted ${checked.size} files, ${run.violations.size} findings need a manual fix",
        )
    }
}

@UntrackedTask(because = "rewrites the committed baseline file")
abstract class KtlintBaselineTask : KtlintTask() {
    @TaskAction
    fun writeBaseline() {
        val listed = listedUnparseable()
        val checked = selectedSourcePaths().filterNot { it in listed }
        requireNonEmpty(checked)
        val baselineFile = File(rootFile(), BASELINE_PATH)
        // ktlint overwrites the baseline file on every invocation and the file list is split into chunks, so each
        // chunk writes its own baseline and the <file> entries are merged afterwards.
        val entries = chunked(checked).flatMapIndexed { index, chunk ->
            val part = File(temporaryDir, "baseline-$index.xml").apply { delete() }
            runKtlint(chunk, "--baseline=${part.absolutePath}").also(::failIfCrashed)
            if (part.isFile) baselineFileEntry.findAll(part.readText()).map { it.value }.toList() else emptyList()
        }.sorted()
        baselineFile.writeText(
            entries.joinToString(
                separator = "\n",
                prefix = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<baseline version=\"1.0\">\n",
                postfix = "\n</baseline>\n",
            ) { it.trimEnd() }.replace("\n\n", "\n"),
        )
        logger.lifecycle("ktlint: baseline for ${checked.size} files written to $BASELINE_PATH")
    }
}

@DisableCachingByDefault(because = "rewrites a committed file")
abstract class KtlintUnparseableListTask : KtlintTask() {
    @get:OutputFile
    abstract val unparseableOutput: RegularFileProperty

    @TaskAction
    fun regenerate() {
        val all = allSourcePaths()
        requireNonEmpty(all)
        val run = runKtlint(all).also(::failIfCrashed)
        val paths = run.unparseable.distinct().sorted()
        unparseableOutput.get().asFile.writeText(paths.joinToString("") { "$it\n" })
        logger.lifecycle("ktlint: ${paths.size} unparseable files of ${all.size} written to $UNPARSEABLE_LIST_PATH")
    }
}

/**
 * ktlint 2.0 moved its entry point from `com.pinterest.ktlint.Main` to `io.github.ktlint.core.Main`.
 * The pre-release numbering ("2.0.0-ALPHA-4") still starts with the major version.
 */
private fun ktlintMainClass(version: String): String =
    if (version.substringBefore('.').toIntOrNull()?.let { it >= 2 } == true) {
        "io.github.ktlint.core.Main"
    } else {
        "com.pinterest.ktlint.Main"
    }

fun registerKtlintTasks(project: Project, version: String) = with(project) {
    // The self-executing `ktlint` asset of the GitHub release is a complete jar (shell preamble + zip); on the
    // classpath it behaves like the old `ktlint-cli:<version>:all` Maven artifact. It is fetched from GitHub rather
    // than Maven Central because Central rate-limits (HTTP 429) the shared CI runner IP and lags behind pre-releases.
    repositories.exclusiveContent {
        forRepository {
            repositories.ivy {
                name = "ktlintGithubReleases"
                url = uri("https://github.com/pinterest/ktlint/releases/download")
                patternLayout { artifact("[revision]/ktlint") }
                metadataSources { artifact() }
            }
        }
        filter { includeModule("com.pinterest.ktlint", "ktlint-release") }
    }
    val ktlintCli = detachedJarProbe("ktlintCli")
    dependencies.add(ktlintCli.name, "com.pinterest.ktlint:ktlint-release:$version")
    val mainClassName = ktlintMainClass(version)

    val kotlinSources = fileTree(layout.projectDirectory) {
        include("*/src/**/*.kt", "examples/**/*.kt")
        exclude("**/build/**", "**/.gradle/**", "**/.kotlin/**")
    }
    val pathFilter = providers
        .gradleProperty("kettle.ktlintPaths")
        .map { value -> value.split(',').map(String::trim).filter(String::isNotEmpty) }
        .orElse(emptyList())

    tasks.withType<KtlintTask>().configureEach {
        group = "verification"
        ktlintClasspath.from(ktlintCli)
        mainClass.set(mainClassName)
        sources.from(kotlinSources)
        editorConfig.from(layout.projectDirectory.file(".editorconfig"))
        if (this !is KtlintUnparseableListTask) {
            unparseableList.from(layout.projectDirectory.file(UNPARSEABLE_LIST_PATH))
        }
        baseline.from(layout.projectDirectory.file(BASELINE_PATH))
        onlyPaths.set(pathFilter)
        rootDirectory.set(layout.projectDirectory)
    }

    tasks.register<KtlintCheckTask>("ktlintCheck") {
        description = "Runs ktlint on the Kotlin sources with the repository .editorconfig."
        report.set(layout.buildDirectory.file("reports/ktlint/ktlint.txt"))
    }
    tasks.register<KtlintFormatTask>("ktlintFormat") {
        description = "Rewrites the Kotlin sources in place with ktlint --format."
    }
    tasks.register<KtlintBaselineTask>("ktlintBaseline") {
        description = "Regenerates $BASELINE_PATH from the current findings."
    }
    tasks.register<KtlintUnparseableListTask>("ktlintUnparseableList") {
        description = "Regenerates $UNPARSEABLE_LIST_PATH from the files ktlint cannot parse."
        unparseableOutput.set(layout.projectDirectory.file(UNPARSEABLE_LIST_PATH))
    }
}
