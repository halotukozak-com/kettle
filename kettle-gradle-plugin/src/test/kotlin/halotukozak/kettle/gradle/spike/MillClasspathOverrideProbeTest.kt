package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.ciMirroredScript
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

/**
 * Decides which Mill line Kettle targets and proves a `runClasspath` override compiles, runs, and returns
 * `PathRef`s into the task's own `dest`.
 *
 * Correction to an "the ./mill wrapper can fetch any version" assumption: the Homebrew-installed launcher
 * (`/opt/homebrew/bin/mill`, 0.12.5) is NOT a self-bootstrapping wrapper -- with a `.mill-version` pinning
 * 1.1.10 it prints "Mill version 0.12.5 is different than configured for this directory!" and then keeps
 * running 0.12.5 itself, where `mvnDeps`/`mvn"..."` do not exist. The genuine self-bootstrapping launcher
 * is the `mill-dist-<v>-mill.sh` script published to Maven Central (`com.lihaoyi:mill-dist`); this probe
 * installs it and points `kettle.millLauncher` at it for the run.
 */
@Tag("external-launcher")
class MillClasspathOverrideProbeTest {
    @Test
    fun `a Mill runClasspath override returns PathRefs into the task dest on the chosen Mill line`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.MILL_LAUNCHER_PROPERTY)

        val fooRepo = Files.createDirectories(temp.resolve("foo-repo"))
        val work = Files.createDirectories(temp.resolve("work"))
        val projectDir = Files.createDirectories(temp.resolve("project"))
        val isolationDir = Files.createDirectories(temp.resolve("isolation"))
        val bootstrapDir = Files.createDirectories(temp.resolve("bootstrap"))
        val isolation = ExternalLauncher.isolationRoot(isolationDir)

        val fooJar = LocalMavenRepoFixture.buildMarkerJar(work, "FOO")
        LocalMavenRepoFixture.publishJar(repoRoot = fooRepo, artifact = "foo", version = "1.0", jar = fooJar)

        val originalLauncherProperty = System.getProperty(ExternalLauncher.MILL_LAUNCHER_PROPERTY)
        val installedMillVersionLine = runCatching {
            val dir = Path.of(System.getProperty(ExternalLauncher.EVIDENCE_DIR_PROPERTY).shouldNotBeNull())
            Files.readAllLines(dir.resolve("26-01-mill-version.txt")).first { it.isNotBlank() }
        }.getOrDefault("Mill Build Tool version 0.12.5 (see 26-01-mill-version.txt)")

        try {
            val chosenLine = MillScratchProject.MILL_1X_CANDIDATE
            val bootstrapLauncher = installMill1xLauncher(bootstrapDir, chosenLine)
            System.setProperty(ExternalLauncher.MILL_LAUNCHER_PROPERTY, bootstrapLauncher.toString())
            val reason = "STACK/ARCHITECTURE are 1.x-shaped, 1.x is the supported line, and the " +
                "defaultResolver-free repositoriesTask + Task{}/PathRef(Task.dest) override idiom " +
                "compiled and ran unmodified from MillScratchProject's 1.x template on a real " +
                "bootstrapped $chosenLine."

            // The project, with its `.mill-version`, exists before the first launcher call: a launcher run
            // without a pinned version would look up and download whatever Mill is newest.
            MillScratchProject.writeRunClasspathOverride(
                projectDir = projectDir,
                millVersion = chosenLine,
                scalaVersion = SCALA_LTS,
                repos = [fooRepo],
            )

            // --- Discover the no-daemon flag AGAINST THE CHOSEN LAUNCHER: 0.12.5 exposes --no-server while
            // 1.x exposes --no-daemon, so the flag can only be discovered self-consistently after the
            // launcher is fixed. ---
            val helpResult = ExternalLauncher.runMill(projectDir, isolation, ["--help"])
            val noDaemonFlag = when {
                Regex("""(^|\s)--no-daemon(\s|$)""").containsMatchIn(helpResult.output) -> "--no-daemon"
                Regex("""(^|\s)--no-server(\s|$)""").containsMatchIn(helpResult.output) -> "--no-server"
                else -> "NONE"
            }
            val extraFlags = if (noDaemonFlag == "NONE") [] else [noDaemonFlag]

            val showResult = ExternalLauncher.runMill(
                projectDir,
                isolation,
                ["show", "probe.runClasspath"],
                extraFlags,
            )

            showResult.requireSuccess("mill show probe.runClasspath")

            val entries = extractJsonArrayEntries(showResult.output)
            entries.shouldNotBeEmpty()

            val fooEntry = entries.firstOrNull { "foo-1.0" in it }
                ?: throw AssertionError(
                    "no runClasspath entry mentions foo-1.0 -- the mvnDep did not land. entries: $entries",
                )
            val destSegment = Regex("""([^/]+)/foo-1\.0[^/]*$""").find(fooEntry)?.groupValues?.get(1)
                ?: throw AssertionError("could not extract the dest path segment preceding foo-1.0 from: $fooEntry")
            withClue(
                "the overridden foo-1.0 PathRef ($fooEntry) does not point into the task's own dest dir " +
                    "(PITFALLS #7) -- observed segment: $destSegment",
            ) {
                ("runClasspath.dest" in fooEntry || "dest" in destSegment).shouldBeTrue()
            }

            val compileResult = ExternalLauncher.runMill(projectDir, isolation, ["probe.compile"], extraFlags)
            compileResult.requireSuccess("mill probe.compile")

            // --- best-effort daemon shutdown so the next probe never contends. ---
            val shutdownResult = ExternalLauncher.runMill(projectDir, isolation, ["shutdown"], extraFlags)

            val deferredQuestion =
                "OPEN QUESTION: Does a forked os.proc/Jvm.callProcess invocation of ConsumerMain from a Mill\n" +
                    "task keep ASM/kotlin-metadata-jvm out of the Mill daemon's classloader, " +
                    "given a conflicting version\n" +
                    "present as another module's mvnDeps?"

            val deltaSection =
                "0.12 -> 1.x AUTHORING DELTA: N/A -- 1.x chosen; later work authors against the 1.x idiom directly.\n"

            val evidence = buildString {
                appendLine("installed mill launcher = $installedMillVersionLine")
                appendLine("no-daemon flag used = $noDaemonFlag")
                appendLine("CHOSEN MILL LINE = $chosenLine")
                appendLine("reason = $reason")
                appendLine("runClasspath override = WORKS")
                appendLine("PathRef dest segment observed = $destSegment")
                appendLine()
                appendLine(
                    "bootstrap correction 1: the Homebrew /opt/homebrew/bin/mill (0.12.5) does NOT self-bootstrap",
                )
                appendLine("other versions -- it warns 'Mill version 0.12.5 is different than configured for this")
                appendLine("directory!' and keeps running 0.12.5 (where mvn\"...\" does not exist). The genuine")
                appendLine(
                    "self-bootstrapping launcher used here is com.lihaoyi:mill-dist:${MillScratchProject.MILL_1X_CANDIDATE}",
                )
                appendLine(
                    "(artifact mill-dist-${MillScratchProject.MILL_1X_CANDIDATE}-mill.sh), taken from the prefetched seed or the Maven Central mirror.",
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

/** The Scala 3 LTS the Mill probe module compiles against. */
private const val SCALA_LTS = "3.3.8"

/**
 * Installs the genuine self-bootstrapping Mill launcher script (`mill-dist-<version>-mill.sh`, from the prefetched
 * seed or the Maven Central mirror, see [MillPluginFixture.millDistScript]) as [bootstrapDir]/mill, marks it
 * executable, and returns it. A script that cannot be had fails the test; nothing falls back to another Mill.
 */
private fun installMill1xLauncher(bootstrapDir: Path, version: String): Path {
    val launcher = bootstrapDir.resolve("mill")
    Files.writeString(launcher, ciMirroredScript(MillPluginFixture.millDistScript(version)))
    Files.setPosixFilePermissions(launcher, PosixFilePermissions.fromString("rwxr-xr-x"))
    return launcher
}

/**
 * Simple bracket/quote scan (no JSON dependency) -- pulls the first `[ ... ]` block out of a
 * `mill show` dump and returns its double-quoted string entries.
 */
private fun extractJsonArrayEntries(output: String): List<String> {
    val start = output.indexOf('[')
    val end = output.lastIndexOf(']')
    withClue({ "no JSON array bracket block in mill show output:\n$output" }) {
        start shouldBeGreaterThanOrEqualTo 0
        end shouldBeGreaterThan start
    }
    val block = output.substring(start, end + 1)
    return Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(block).map { it.groupValues[1] }.toList()
}
