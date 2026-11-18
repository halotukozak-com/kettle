import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject

/** Splits a `<tag>:<commit>` pin into its two halves. */
fun parseGitPin(pin: String): Pair<String, String> {
    val (tag, commit) = pin.split(':', limit = 2).also {
        if (it.size != 2 ||
            it.any(String::isBlank)
        ) {
            throw GradleException("pin '$pin' must look like <tag>:<commit sha>")
        }
    }
    return tag to commit
}

/**
 * Fetches [sparsePaths] of the repository at [url] pinned to the immutable [commit] into [outputDir]. The commit
 * is fetched by value; [tag] is only checked against it, so a moved or wrong tag fails the build.
 */
@CacheableTask
abstract class FetchGitSources : DefaultTask() {
    @get:Input
    abstract val url: Property<String>

    @get:Input
    abstract val commit: Property<String>

    @get:Input
    abstract val tag: Property<String>

    @get:Input
    abstract val sparsePaths: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    protected abstract val execOperations: ExecOperations

    @TaskAction
    fun fetch() {
        val dir = outputDir.get().asFile
        dir.deleteRecursively()
        Files.createDirectories(dir.toPath())
        git(dir, "init", "--quiet")
        git(dir, "remote", "add", "origin", url.get())
        git(dir, "fetch", "--quiet", "--depth", "1", "--filter=blob:none", "origin", commit.get())
        git(dir, "sparse-checkout", "set", "--cone", *sparsePaths.get().toTypedArray())
        git(dir, "checkout", "--quiet", "FETCH_HEAD")
        val head = git(dir, "rev-parse", "HEAD").trim()
        if (head != commit.get()) throw GradleException("fetched HEAD $head is not the pinned commit ${commit.get()}")
        checkTag(dir)
    }

    private fun checkTag(dir: File) {
        val ref = "refs/tags/${tag.get()}"
        val lines = git(dir, "ls-remote", "origin", ref, "$ref^{}").lines().filter(String::isNotBlank)
        // An annotated tag lists its peeled commit on the `^{}` line; a lightweight tag has only the plain line.
        val resolved = (lines.firstOrNull { it.endsWith("^{}") } ?: lines.firstOrNull())?.substringBefore('\t')
        if (resolved != commit.get()) {
            throw GradleException(
                "tag ${tag.get()} resolves to ${resolved ?: "nothing"} but the pin names ${commit.get()}; " +
                    "fix kettleArrowPin so the tag and the commit agree",
            )
        }
    }

    private fun git(dir: File, vararg args: String): String {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val result = execOperations.exec {
            workingDir = dir
            commandLine(listOf("git") + args)
            standardOutput = out
            errorOutput = err
            isIgnoreExitValue = true
        }
        if (result.exitValue != 0) {
            throw GradleException(
                "git ${args.first()} failed (exit ${result.exitValue}) fetching ${url.get()} at ${commit.get()}: " +
                    "${err.toString(Charsets.UTF_8).trim()}\n" +
                    "The pinned sources are fetched at test time. Run once with network access, or restore the " +
                    "task output from the build cache. The pin is kettleArrowPin in gradle.properties.",
            )
        }
        return out.toString(Charsets.UTF_8)
    }
}

/**
 * Copies exactly the files listed in [manifest] out of a [FetchGitSources] checkout into [outputDir]. Each manifest
 * line is `<generated path> <module> <source set> <upstream path>`; a row whose upstream file is absent fails the task.
 */
@CacheableTask
abstract class MergeGitSources : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val checkout: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:Input
    abstract val tag: Property<String>

    @get:Input
    abstract val commit: Property<String>

    @get:Internal
    abstract val checkoutDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun merge() {
        val source = checkoutDir.get().asFile
        val target = outputDir.get().asFile
        target.deleteRecursively()
        Files.createDirectories(target.toPath())
        for (row in manifestRows()) {
            val upstream = source.resolve(row.upstreamPath)
            if (!upstream.isFile) {
                throw GradleException(
                    "manifest row '${row.generatedPath}': ${row.upstreamPath} is absent at ${commit.get()}",
                )
            }
            val destination = target.resolve(row.generatedPath)
            Files.createDirectories(destination.parentFile.toPath())
            Files.copy(upstream.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        target.resolve(PROVENANCE_FILE).writeText("tag: ${tag.get()}\ncommit: ${commit.get()}\nlicense: Apache-2.0\n")
    }

    private data class Row(val generatedPath: String, val upstreamPath: String)

    private fun manifestRows(): List<Row> = manifest.get().asFile.readLines().filter(String::isNotBlank).map { line ->
        val columns = line.trim().split(Regex("\\s+"))
        if (columns.size != 4) throw GradleException("manifest line must have 4 columns: $line")
        Row(columns[0], columns[3])
    }

    companion object {
        const val PROVENANCE_FILE = "PROVENANCE.txt"
    }
}
