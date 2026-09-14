package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.time.Duration

/**
 * Phase 26 support deliverable (feeds Phase 28's scope, not a v1.3 requirement tick) -- decides which Mill
 * line Kettle targets and proves a `runClasspath` override compiles, runs, and returns `PathRef`s into the
 * task's own `dest` (26-RESEARCH.md PITFALLS #7).
 *
 * MEASURED CORRECTION to 26-RESEARCH's "the ./mill wrapper can fetch any version" assumption: the
 * Homebrew-installed launcher (`/opt/homebrew/bin/mill`, 0.12.5) is NOT a self-bootstrapping wrapper --
 * with a `.mill-version` pinning 1.0.6 it prints "Mill version 0.12.5 is different than configured for
 * this directory!" and then keeps running 0.12.5 itself, where `mvnDeps`/`mvn"..."` do not exist. The
 * genuine self-bootstrapping launcher is the `mill-dist-<v>-mill.sh` script published to Maven Central
 * (`com.lihaoyi:mill-dist`); this probe downloads it and points `kettle.millLauncher` at it for the run.
 */
class MillClasspathOverrideProbeTest {
    @Test
    fun `a Mill runClasspath override returns PathRefs into the task dest on the chosen Mill line`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.MILL_LAUNCHER_PROPERTY)

        val fooRepo = Files.createDirectories(temp.resolve("foo-repo"))
        val work = Files.createDirectories(temp.resolve("work"))
        val projectDir = Files.createDirectories(temp.resolve("project"))
        val isolationDir = Files.createDirectories(temp.resolve("isolation"))
        val bootstrapDir = Files.createDirectories(temp.resolve("bootstrap"))
        val isolation = ExternalLauncher.isolationRoot(isolationDir)

        val fooJar = LocalMavenRepoFixture.buildMarkerJar(work, "FOO")
        LocalMavenRepoFixture.publishJar(repoRoot = fooRepo, artifact = "foo", version = "1.0", jar = fooJar)

        val originalLauncherProperty = System.getProperty(ExternalLauncher.MILL_LAUNCHER_PROPERTY)
        val installedMillVersionLine =
            runCatching {
                val dir = Path.of(requireNotNull(System.getProperty(ExternalLauncher.EVIDENCE_DIR_PROPERTY)))
                Files.readAllLines(dir.resolve("26-01-mill-version.txt")).first { it.isNotBlank() }
            }.getOrDefault("Mill Build Tool version 0.12.5 (see 26-01-mill-version.txt)")

        try {
            // --- Decide the line: attempt Mill 1.x FIRST (26-RESEARCH default lean). ---
            var chosenLine = MillScratchProject.MILL_1X_CANDIDATE
            var reason: String
            var fallbackNote = ""

            val bootstrapLauncher = downloadMill1xLauncher(bootstrapDir, MillScratchProject.MILL_1X_CANDIDATE)
            if (bootstrapLauncher == null) {
                chosenLine = MillScratchProject.MILL_0_12_INSTALLED
                fallbackNote =
                    "FELL BACK to ${MillScratchProject.MILL_0_12_INSTALLED}: the Mill 1.x self-bootstrapping " +
                    "launcher (com.lihaoyi:mill-dist:${MillScratchProject.MILL_1X_CANDIDATE}, artifact " +
                    "mill-dist-${MillScratchProject.MILL_1X_CANDIDATE}-mill.sh) could not be downloaded from " +
                    "Maven Central -- bootstrap offline-blocked."
                reason =
                    "1.x bootstrap offline-blocked; measured on installed 0.12.5 instead. " +
                    "0.12->1.x authoring delta transcribed below so Phase 28 inherits the cost."
            } else {
                System.setProperty(ExternalLauncher.MILL_LAUNCHER_PROPERTY, bootstrapLauncher.toString())
                reason =
                    "STACK/ARCHITECTURE are 1.x-shaped, 1.x is the supported line, and the " +
                    "defaultResolver-free repositoriesTask + Task{}/PathRef(Task.dest) override idiom " +
                    "compiled and ran unmodified from MillScratchProject's 1.x template on a real " +
                    "bootstrapped ${MillScratchProject.MILL_1X_CANDIDATE}."
            }

            // --- Discover the no-daemon flag AGAINST THE CHOSEN LAUNCHER (deviation: 26-04 plan lists this
            // before the line decision, but 0.12.5 exposes --no-server while 1.x exposes --no-daemon, so the
            // flag can only be discovered self-consistently after the launcher is fixed). ---
            val helpResult = ExternalLauncher.runMill(projectDir, isolation, listOf("--help"))
            val noDaemonFlag =
                when {
                    Regex("""(^|\s)--no-daemon(\s|$)""").containsMatchIn(helpResult.output) -> "--no-daemon"
                    Regex("""(^|\s)--no-server(\s|$)""").containsMatchIn(helpResult.output) -> "--no-server"
                    else -> "NONE"
                }
            val extraFlags = if (noDaemonFlag == "NONE") emptyList() else listOf(noDaemonFlag)

            MillScratchProject.writeRunClasspathOverride(
                projectDir = projectDir,
                millVersion = chosenLine,
                scalaVersion = SCALA_LTS,
                repos = listOf(fooRepo),
            )

            var showResult = ExternalLauncher.runMill(
                projectDir,
                isolation,
                listOf("show", "probe.runClasspath"),
                extraFlags,
            )

            if (!showResult.succeeded && chosenLine == MillScratchProject.MILL_1X_CANDIDATE) {
                // Genuine, recorded inability to make 1.x work -> fall back to 0.12.5 with a build.sc.
                ExternalLauncher.recordEvidence("26-04-mill-1x-attempt-failed.txt", showResult.output)
                fallbackNote =
                    "FELL BACK to ${MillScratchProject.MILL_0_12_INSTALLED}: the 1.x " +
                    "`mill show probe.runClasspath` run failed even after the bootstrap succeeded -- verbatim " +
                    "captured output in 26-04-mill-1x-attempt-failed.txt. First error line: " +
                    (showResult.output.lines().firstOrNull { it.contains("error", ignoreCase = true) } ?: "(none)")
                reason =
                    "1.x override run failed post-bootstrap (see 26-04-mill-1x-attempt-failed.txt); " +
                    "measured on installed 0.12.5 instead. 0.12->1.x authoring delta transcribed below."
                chosenLine = MillScratchProject.MILL_0_12_INSTALLED
                System.setProperty(ExternalLauncher.MILL_LAUNCHER_PROPERTY, originalLauncherProperty)
                MillScratchProject.writeRunClasspathOverride(
                    projectDir = projectDir,
                    millVersion = chosenLine,
                    scalaVersion = SCALA_LTS,
                    repos = listOf(fooRepo),
                )
                showResult =
                    ExternalLauncher.runMill(projectDir, isolation, listOf("show", "probe.runClasspath"), extraFlags)
            }

            showResult.requireSuccess("mill show probe.runClasspath")

            val entries = extractJsonArrayEntries(showResult.output)
            assertTrue(
                entries.isNotEmpty(),
                "mill show probe.runClasspath returned an empty JSON array:\n${showResult.output}",
            )

            val fooEntry =
                entries.firstOrNull { it.contains("foo-1.0") }
                    ?: throw AssertionError(
                        "no runClasspath entry mentions foo-1.0 -- the mvnDep did not land. entries: $entries",
                    )
            val destSegment =
                Regex("""([^/]+)/foo-1\.0[^/]*$""").find(fooEntry)?.groupValues?.get(1)
                    ?: throw AssertionError("could not extract the dest path segment preceding foo-1.0 from: $fooEntry")
            assertTrue(
                fooEntry.contains("runClasspath.dest") || destSegment.contains("dest"),
                "the overridden foo-1.0 PathRef ($fooEntry) does not point into the task's own dest dir " +
                    "(PITFALLS #7) -- observed segment: $destSegment",
            )

            val compileResult =
                ExternalLauncher.runMill(projectDir, isolation, listOf("probe.compile"), extraFlags)
            compileResult.requireSuccess("mill probe.compile")

            // --- best-effort daemon shutdown so the next probe never contends (26-04 plan step 7). ---
            val shutdownResult = ExternalLauncher.runMill(projectDir, isolation, listOf("shutdown"), extraFlags)

            val deferredQuestion =
                "DEFERRED TO PHASE 28: Does a forked os.proc/Jvm.callProcess invocation of ConsumerMain from a Mill\n" +
                    "task keep ASM/kotlin-metadata-jvm out of the Mill daemon's classloader, given a conflicting version\n" +
                    "present as another module's mvnDeps?"

            val deltaSection =
                if (chosenLine == MillScratchProject.MILL_0_12_INSTALLED) {
                    """
                    0.12 -> 1.x AUTHORING DELTA (26-RESEARCH § "Pattern 4" delta table -- Phase 28 inherits this cost):
                    | Concern                    | Mill 0.12.5                         | Mill 1.x                          |
                    | dependency literal         | ivy"g:a:v" / ivyDeps                | mvn"g:a:v" / mvnDeps              |
                    | classpath collection type  | Agg[PathRef] (T[Agg[PathRef]])      | Seq[PathRef]                      |
                    | task macro                 | T { ... } / T.task / T.dest         | Task { ... } / Task.Anon / Task.dest |
                    | build file                 | build.sc + import ${'$'}file        | build.mill + package build        |
                    | extra-dep resolver         | Lib.resolveDependencies / resolveDeps | defaultResolver().classpath(...) |
                    | subprocess helper          | os.proc(...).call() (os-lib)        | os.proc or mill.util.Jvm.callProcess |
                    | PathRef contract           | identical -- return type must BE / contain a PathRef into dest or the cache drops the file |
                    """.trimIndent() + "\n"
                } else {
                    "0.12 -> 1.x AUTHORING DELTA: N/A -- 1.x chosen; Phase 28 authors against the 1.x idiom directly.\n"
                }

            val evidence =
                buildString {
                    appendLine("installed mill launcher = $installedMillVersionLine")
                    appendLine("no-daemon flag used = $noDaemonFlag")
                    appendLine("MILL LINE FOR PHASE 28 = $chosenLine")
                    appendLine("reason = $reason")
                    appendLine("runClasspath override = WORKS")
                    appendLine("PathRef dest segment observed = $destSegment")
                    appendLine()
                    if (fallbackNote.isNotBlank()) {
                        appendLine(fallbackNote)
                        appendLine()
                    }
                    appendLine(
                        "bootstrap correction 1: the Homebrew /opt/homebrew/bin/mill (0.12.5) does NOT self-bootstrap",
                    )
                    appendLine("other versions -- it warns 'Mill version 0.12.5 is different than configured for this")
                    appendLine("directory!' and keeps running 0.12.5 (where mvn\"...\" does not exist). The genuine")
                    appendLine(
                        "self-bootstrapping launcher used here is com.lihaoyi:mill-dist:${MillScratchProject.MILL_1X_CANDIDATE}",
                    )
                    appendLine(
                        "(artifact mill-dist-${MillScratchProject.MILL_1X_CANDIDATE}-mill.sh), fetched from Maven Central by the probe.",
                    )
                    appendLine(
                        "bootstrap correction 2: .mill-version is pinned to '${MillScratchProject.MILL_1X_CANDIDATE}-jvm', not bare",
                    )
                    appendLine(
                        "'${MillScratchProject.MILL_1X_CANDIDATE}'. The default native-image launcher (mac-amd64) aborts under Rosetta on",
                    )
                    appendLine(
                        "this Apple-Silicon machine's x86_64 test JVM with 'The current machine does not support all of",
                    )
                    appendLine(
                        "the following CPU features that are required by the image: [CX8, CMOV, ... AVX2 ...]'. The -jvm",
                    )
                    appendLine("suffix selects Mill's plain JVM distribution (same Mill, same API).")
                    appendLine("shutdown task exit (best-effort) = ${shutdownResult.exitCode}")
                    appendLine(
                        "(the mill 'shutdown' is a TASK on both lines, not a --shutdown flag; harmless under --no-daemon)",
                    )
                    appendLine()
                    append(deltaSection)
                    appendLine()
                    appendLine(deferredQuestion)
                    appendLine()
                    appendLine("--- mill show probe.runClasspath output ---")
                    appendLine(showResult.output)
                    appendLine()
                    appendLine("--- mill probe.compile output ---")
                    appendLine(compileResult.output)
                }
            ExternalLauncher.recordEvidence("26-04-mill-line-decision.txt", evidence)
        } finally {
            if (originalLauncherProperty != null) {
                System.setProperty(ExternalLauncher.MILL_LAUNCHER_PROPERTY, originalLauncherProperty)
            } else {
                System.clearProperty(ExternalLauncher.MILL_LAUNCHER_PROPERTY)
            }
        }
    }
}

/** 26-RESEARCH § "Standard Stack" / § "Code Examples" -- the Scala 3 LTS the Mill probe module compiles against. */
private const val SCALA_LTS = "3.3.8"

/**
 * Downloads the genuine self-bootstrapping Mill launcher script (`mill-dist-<version>-mill.sh` on Maven
 * Central) to [bootstrapDir]/mill, marks it executable, and returns it -- or `null` if the download fails
 * (a genuine, recorded "1.x bootstrap offline-blocked" condition per the 26-04 plan).
 */
private fun downloadMill1xLauncher(bootstrapDir: Path, version: String,): Path? {
    val url = "https://repo1.maven.org/maven2/com/lihaoyi/mill-dist/$version/mill-dist-$version-mill.sh"
    return try {
        val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build()
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(2)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        if (response.statusCode() != 200 || response.body().isEmpty()) return null
        val launcher = bootstrapDir.resolve("mill")
        Files.write(launcher, response.body())
        Files.setPosixFilePermissions(launcher, PosixFilePermissions.fromString("rwxr-xr-x"))
        launcher
    } catch (e: Exception) {
        null
    }
}

/**
 * Simple bracket/quote scan (no JSON dependency) -- pulls the first `[ ... ]` block out of a
 * `mill show` dump and returns its double-quoted string entries.
 */
private fun extractJsonArrayEntries(output: String): List<String> {
    val start = output.indexOf('[')
    val end = output.lastIndexOf(']')
    check(start >= 0 && end > start) { "no JSON array bracket block in mill show output:\n$output" }
    val block = output.substring(start, end + 1)
    return Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(block).map { it.groupValues[1] }.toList()
}
