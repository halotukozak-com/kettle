package dev.kettle.gradle.spike

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.time.Duration
import kotlin.io.path.name

/**
 * Phase 28 / MILL-01..03: the two-phase test topology 27-RESEARCH's sbt analogue introduced -- [publishOnce]
 * runs a real Mill publish against the REAL, checked-in `kettle-mill-plugin/` module directory (NOT a
 * `@TempDir`); [writeConsumer] then writes a from-scratch consumer whose `build.mill` header-imports the
 * resulting published coordinate. [millLauncher] bootstraps a genuine self-bootstrapping Mill 1.0.6
 * launcher (`com.lihaoyi:mill-dist:1.0.6`) -- the installed Homebrew `mill` (0.12.5) does NOT self-bootstrap
 * other pinned versions and would produce meaningless evidence if silently substituted.
 */
object MillPluginFixture {
    const val MILL_PLUGIN_DIR_PROPERTY = "kettle.millPluginDir"
    const val ORG = "dev.kettle"
    const val NAME = "kettle-mill-plugin"
    const val VERSION = "0.1.0-SNAPSHOT"
    const val MILL_VERSION = "1.0.6"

    fun pluginDir(): Path =
        Path.of(
            requireNotNull(System.getProperty(MILL_PLUGIN_DIR_PROPERTY)) {
                "$MILL_PLUGIN_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            },
        )

    /** `build/` -- the parent of `kettle.testRepo` (`build/kettle-test-repo`). */
    fun buildDir(): Path =
        Path.of(
            requireNotNull(System.getProperty("kettle.testRepo")) { "kettle.testRepo is not set" },
        ).parent

    @Volatile
    private var cachedLauncher: Path? = null

    /**
     * Downloads (once per JVM, PERSISTENT under `build/`, never a `@TempDir`) the genuine self-bootstrapping
     * `mill-dist-1.0.6-mill.sh` launcher script from Maven Central. NEVER falls back to the installed
     * Homebrew 0.12.5 launcher -- `mvn"..."`/`Task{}`/`Seq[PathRef]` do not exist there and a silent 0.12
     * run would produce meaningless evidence. Throws (with the URL and status in the message) on a genuine
     * download failure; callers turn that into `Assumptions.assumeTrue(false, ...)` at the test boundary
     * ONLY for a genuine network failure.
     */
    @Synchronized
    fun millLauncher(): Path {
        cachedLauncher?.let { return it }
        val dest = buildDir().resolve("kettle-mill-launcher/mill")
        if (Files.isExecutable(dest)) {
            cachedLauncher = dest
            return dest
        }
        val url = "https://repo1.maven.org/maven2/com/lihaoyi/mill-dist/$MILL_VERSION/mill-dist-$MILL_VERSION-mill.sh"
        val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build()
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(2)).GET().build()
        val response =
            try {
                client.send(request, HttpResponse.BodyHandlers.ofByteArray())
            } catch (e: Exception) {
                throw IllegalStateException("failed to download mill-dist $MILL_VERSION launcher from $url: ${e.message}", e)
            }
        check(response.statusCode() == 200 && response.body().isNotEmpty()) {
            "failed to download mill-dist $MILL_VERSION launcher from $url: HTTP ${response.statusCode()}"
        }
        Files.createDirectories(dest.parent)
        Files.write(dest, response.body())
        Files.setPosixFilePermissions(dest, PosixFilePermissions.fromString("rwxr-xr-x"))
        cachedLauncher = dest
        return dest
    }

    @Volatile
    private var published: PublishResult? = null

    /**
     * Runs a real Mill publish against the REAL [pluginDir]. Idempotent per JVM but ALWAYS publishes on the
     * first call -- never skips on "artifact already present" (a stale plugin jar silently passing is the
     * exact failure mode this guard prevents; the Gradle-side `inputs.dir(kettle-mill-plugin/src)` wiring
     * makes the whole test task re-run when the module changes). Walks the CONCRETE LADDER below, stopping
     * at the first rung that produces a resolvable artifact under `<build>/kettle-test-repo`. The
     * artifactName is NEVER assumed from a `platformSuffix` guess -- it is read off the real published
     * directory listing.
     */
    @Synchronized
    fun publishOnce(): PublishResult {
        published?.let { return it }

        val repo = buildDir().resolve("kettle-test-repo")
        val devKettle = repo.resolve("dev/kettle")
        // Persistent isolation under build/ (already gitignored) so Mill's coursier/home dirs stay warm
        // across runs -- the same discipline SbtPluginFixture.publishOnce uses.
        val isolation = ExternalLauncher.isolationRoot(buildDir().resolve("kettle-mill-isolation"))
        val launcher = millLauncher()
        val log = StringBuilder()

        fun run(args: List<String>) =
            ExternalLauncher.runMill(
                projectDir = pluginDir(),
                isolation = isolation,
                args = args,
                extraFlags = listOf("--no-daemon"),
                timeoutMinutes = 25,
                launcher = launcher,
            )

        fun recordRung(
            rung: String,
            args: List<String>,
            result: LaunchResult,
        ) {
            log.appendLine("--- rung $rung ---")
            log.appendLine("command: ${result.command.joinToString(" ")}")
            log.appendLine("exit=${result.exitCode} timedOut=${result.timedOut}")
            log.appendLine(result.output.trimEnd())
            log.appendLine()
        }

        // Rung 1: publishM2Local --m2RepoPath <build/kettle-test-repo> -- MEASURED WORKING on real Mill
        // 1.0.6 (see 28-01-publish-path.txt): the task's real signature is `--m2RepoPath <str>`, a NAMED
        // flag, not a positional argument.
        val rung1Args = listOf("publishM2Local", "--m2RepoPath", repo.toString())
        val rung1 = run(rung1Args)
        recordRung("publishM2Local-arg", rung1Args, rung1)
        if (rung1.succeeded) {
            val artifactName = discoverArtifactName(devKettle)
            if (artifactName != null) {
                val result = PublishResult(repo, "$ORG:$artifactName:$VERSION", artifactName, "publishM2Local-arg", log.toString())
                published = result
                return result
            }
            log.appendLine("publishM2Local-arg reported success but no dev/kettle/$NAME* directory was found under $devKettle")
        }

        // Rung 2: publishM2Local (bare) -> ~/.m2/repository, then copy the whole version dir over.
        val rung2Args = listOf("publishM2Local")
        val rung2 = run(rung2Args)
        recordRung("publishM2Local-bare", rung2Args, rung2)
        if (rung2.succeeded) {
            val m2DevKettle = Path.of(System.getProperty("user.home"), ".m2", "repository", "dev", "kettle")
            val artifactName = discoverArtifactName(m2DevKettle)
            if (artifactName != null) {
                val srcDir = m2DevKettle.resolve(artifactName).resolve(VERSION)
                val destDir = devKettle.resolve(artifactName).resolve(VERSION)
                Files.createDirectories(destDir)
                Files.list(srcDir).use { s ->
                    s.forEach { f -> Files.copy(f, destDir.resolve(f.name), StandardCopyOption.REPLACE_EXISTING) }
                }
                val result = PublishResult(repo, "$ORG:$artifactName:$VERSION", artifactName, "publishM2Local-bare", log.toString())
                published = result
                return result
            }
            log.appendLine("publishM2Local-bare reported success but no dev/kettle/$NAME* directory was found under $m2DevKettle")
        }

        // Rung 3: artifact-copy -- `show jar` / `show pom` / `show artifactName`, hand-assembled into a
        // Maven-layout directory (with matching .sha1 checksums, LocalMavenRepoFixture-style).
        val nameArgs = listOf("show", "artifactName")
        val nameResult = run(nameArgs)
        recordRung("artifact-copy (show artifactName)", nameArgs, nameResult)
        val jarArgs = listOf("show", "jar")
        val jarResult = run(jarArgs)
        recordRung("artifact-copy (show jar)", jarArgs, jarResult)
        val pomArgs = listOf("show", "pom")
        val pomResult = run(pomArgs)
        recordRung("artifact-copy (show pom)", pomArgs, pomResult)

        check(nameResult.succeeded && jarResult.succeeded && pomResult.succeeded) {
            "every publish rung failed for the real kettle-mill-plugin module -- see full log below:\n$log"
        }
        val artifactName = parseShowSingleString(nameResult.output)
        val jarPath = Path.of(parseShowSingleString(jarResult.output))
        val pomPath = Path.of(parseShowSingleString(pomResult.output))
        val destDir = devKettle.resolve(artifactName).resolve(VERSION)
        Files.createDirectories(destDir)
        val destJar = destDir.resolve("$artifactName-$VERSION.jar")
        val destPom = destDir.resolve("$artifactName-$VERSION.pom")
        Files.copy(jarPath, destJar, StandardCopyOption.REPLACE_EXISTING)
        Files.copy(pomPath, destPom, StandardCopyOption.REPLACE_EXISTING)
        Files.writeString(destDir.resolve("$artifactName-$VERSION.jar.sha1"), LocalMavenRepoFixture.sha1(destJar))
        Files.writeString(destDir.resolve("$artifactName-$VERSION.pom.sha1"), LocalMavenRepoFixture.sha1(destPom))
        val result = PublishResult(repo, "$ORG:$artifactName:$VERSION", artifactName, "artifact-copy", log.toString())
        published = result
        return result
    }

    /**
     * Lists [devKettleDir] and returns the single subdirectory whose name starts with [NAME] -- the
     * MEASURED (never assumed) artifact name, since Mill's `platformSuffix = "_mill1"` combined with a
     * Scala-3 `ScalaModule` may append a Scala-binary-version suffix on top of it.
     */
    private fun discoverArtifactName(devKettleDir: Path): String? {
        if (!Files.isDirectory(devKettleDir)) return null
        val candidates =
            Files.list(devKettleDir).use { s ->
                s.filter { Files.isDirectory(it) && it.name.startsWith(NAME) }.map { it.name }.toList()
            }
        return candidates.singleOrNull()
    }

    /** `mill show <singleValueTask>` prints one JSON-quoted string (no bracket block) -- unwrap it. */
    private fun parseShowSingleString(output: String): String {
        val match =
            Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").find(output)
                ?: error("no quoted string found in mill show output:\n$output")
        return match.groupValues[1]
    }

    /**
     * Writes a from-scratch consumer: `.mill-version` (`1.0.6-jvm`) and `build.mill` = a `//| repositories`
     * header line + a `//| mvnDeps` header line (the Mill analogue of sbt's `project/plugins.sbt`) +
     * [extraHeaderLines] + `package build` + the two `import mill.*`/`import mill.scalalib.*` lines +
     * [moduleBody]. This writer does NOT police [moduleBody] for a `kettle` substring -- the caller owns
     * MILL-01's "no other Kettle setting" bar, exactly as `SbtPluginFixture.writeConsumer` does.
     */
    fun writeConsumer(
        projectDir: Path,
        pluginRepo: Path,
        publishedCoordinate: String,
        scalaVersion: String,
        moduleBody: String,
        extraHeaderLines: List<String> = emptyList(),
        extraSourceFiles: Map<String, String> = emptyMap(),
    ): Path {
        write(projectDir.resolve(".mill-version"), "1.0.6-jvm\n")
        val buildMill =
            buildString {
                appendLine("""//| repositories: ["${pluginRepo.toUri()}"]""")
                appendLine("""//| mvnDeps: ["$publishedCoordinate"]""")
                extraHeaderLines.forEach { appendLine(it) }
                appendLine("package build")
                appendLine()
                appendLine("import mill.*")
                appendLine("import mill.scalalib.*")
                appendLine("import dev.kettle.mill.KettleModule")
                appendLine()
                appendLine(moduleBody.trimEnd())
            }
        write(projectDir.resolve("build.mill"), buildMill)
        extraSourceFiles.forEach { (relativePath, content) ->
            write(projectDir.resolve(relativePath), content.trimEnd() + "\n")
        }
        return projectDir
    }

    /**
     * Reimplements Phase 26's `extractJsonArrayEntries` (private in `MillClasspathOverrideProbeTest`, not
     * reused directly per this plan's `read_first` instruction): the substring between the first `[` and
     * the last `]`, then every double-quoted string in it.
     */
    fun showJsonEntries(output: String): List<String> {
        val start = output.indexOf('[')
        val end = output.lastIndexOf(']')
        check(start >= 0 && end > start) { "no JSON array bracket block in mill show output:\n$output" }
        val block = output.substring(start, end + 1)
        return Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(block).map { it.groupValues[1] }.toList()
    }

    private fun write(
        file: Path,
        content: String,
    ) {
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}

data class PublishResult(
    val repo: Path,
    val coordinate: String,
    val artifactName: String,
    val rung: String,
    val log: String,
)
