package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Phase 26 / TSPIKE-01, ROADMAP SC1 -- the MEASURED answer to "does sbt have a `detachedConfiguration`
 * analogue". Pattern 1 (a hidden Ivy config + a genuine `Fork.java` subprocess, 26-RESEARCH.md
 * §"Architecture Patterns" -> "Pattern 1") is tested first; Pattern 2 (`extraProjects`) is escalated to
 * only if this leaks or the fork mechanism proves unreachable.
 */
class SbtToolClasspathIsolationProbeTest {
    @Test
    fun `kettle-consumer resolves into a hidden Ivy config without leaking onto Compile or Runtime`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val fixtureRepoDir = Files.createDirectories(temp.resolve("fixture-repo"))
        val projectDir = Files.createDirectories(temp.resolve("project"))
        val isolationDir = Files.createDirectories(temp.resolve("isolation"))

        publishFixture(fixtureRepoDir)

        val kettleTestRepo = Path.of(requireNotNull(System.getProperty("kettle.testRepo")))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))
        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))

        SbtScratchProject.writeIsolationProbe(
            projectDir = projectDir,
            fixtureRepo = fixtureRepoDir,
            kettleTestRepo = kettleTestRepo,
            kettleVersion = kettleVersion,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        val isolation = ExternalLauncher.isolationRoot(isolationDir)

        // FC-1.2's resolution happens FIRST -- the hidden "kettle-tool" config is what may hit the
        // snapshot-resolution contingency (26-VALIDATION FC-1.2 / Open Question 1); if it does,
        // resolveToolClasspath rewrites the project onto the fallback route before the exports below run.
        val toolCpResolution =
            resolveToolClasspath(
                projectDir,
                isolation,
                fixtureRepoDir,
                kettleTestRepo,
                kettleVersion,
                scalaVersion,
                kotlinVersion,
            )

        val compileCpResult = ExternalLauncher.runSbt(projectDir, isolation, listOf("export Compile / fullClasspath"))
        compileCpResult.requireSuccess("sbt export Compile / fullClasspath")
        val runtimeCpResult = ExternalLauncher.runSbt(projectDir, isolation, listOf("export Runtime / fullClasspath"))
        runtimeCpResult.requireSuccess("sbt export Runtime / fullClasspath")
        val compileResult = ExternalLauncher.runSbt(projectDir, isolation, listOf("compile"))
        compileResult.requireSuccess("sbt compile")

        val compileCp = extractClasspathLine(compileCpResult.output)
        val runtimeCp = extractClasspathLine(runtimeCpResult.output)

        for (denied in TOOL_LEAK_DENYLIST) {
            val compileHits = compileCp.filter { it.contains(denied) }
            assertEquals(
                0,
                compileHits.size,
                "TOOL_LEAK_DENYLIST entry '$denied' leaked onto Compile/fullClasspath: $compileHits",
            )
            val runtimeHits = runtimeCp.filter { it.contains(denied) }
            assertEquals(
                0,
                runtimeHits.size,
                "TOOL_LEAK_DENYLIST entry '$denied' leaked onto Runtime/fullClasspath: $runtimeHits",
            )
        }

        assertTrue(
            compileCp.any { it.contains("kettle-dataenum-fixture-1.0.jar") },
            "fixture jar missing from Compile/fullClasspath -- 0 TOOL_LEAK_DENYLIST hits would be vacuous, not isolation. entries: $compileCp",
        )

        val tastyCoreObserved = compileCp.filter { it.contains("tasty") }

        val toolCpOutput = toolCpResolution.showOutput
        assertTrue(
            toolCpOutput.contains("asm"),
            "show kettleToolClasspath did not list asm -- the isolated scope may not have genuinely resolved. output:\n$toolCpOutput",
        )
        assertTrue(
            toolCpOutput.contains("kotlin-metadata"),
            "show kettleToolClasspath did not list kotlin-metadata -- the isolated scope may not have genuinely resolved. output:\n$toolCpOutput",
        )

        val header =
            "sbt=${SbtScratchProject.DEFAULT_SBT_1X} scala=$scalaVersion usedFallback=${toolCpResolution.usedFallback}\n\n"

        ExternalLauncher.recordEvidence(
            "26-02-fc11-compile-fullclasspath.txt",
            header +
                "Compile/fullClasspath entries:\n" + compileCp.joinToString("\n") +
                "\n\nTASTY-BEARING ENTRIES ON Compile/fullClasspath (Scala-supplied is expected and fine):\n" +
                (if (tastyCoreObserved.isEmpty()) "(none)" else tastyCoreObserved.joinToString("\n")) + "\n",
        )
        ExternalLauncher.recordEvidence(
            "26-02-fc11-runtime-fullclasspath.txt",
            header + "Runtime/fullClasspath entries:\n" + runtimeCp.joinToString("\n") + "\n",
        )
        ExternalLauncher.recordEvidence(
            "26-02-fc12-tool-classpath.txt",
            header + "show kettleToolClasspath raw output:\n" + toolCpOutput + "\n",
        )
    }

    @Test
    fun `a forked ConsumerMain driven from an sbt task writes a tasty-carrying derived jar`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val fixtureRepoDir = Files.createDirectories(temp.resolve("fixture-repo"))
        val projectDir = Files.createDirectories(temp.resolve("project"))
        val isolationDir = Files.createDirectories(temp.resolve("isolation"))

        publishFixture(fixtureRepoDir)

        val kettleTestRepo = Path.of(requireNotNull(System.getProperty("kettle.testRepo")))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))
        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))

        SbtScratchProject.writeIsolationProbe(
            projectDir = projectDir,
            fixtureRepo = fixtureRepoDir,
            kettleTestRepo = kettleTestRepo,
            kettleVersion = kettleVersion,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        val isolation = ExternalLauncher.isolationRoot(isolationDir)

        // Same snapshot-resolution contingency as FC-1.1/1.2 -- kettleDerive also depends on
        // kettleToolClasspath.value, so a resolution failure here must not masquerade as a Fork.java bug.
        resolveToolClasspath(
            projectDir,
            isolation,
            fixtureRepoDir,
            kettleTestRepo,
            kettleVersion,
            scalaVersion,
            kotlinVersion,
        )

        val deriveResult = ExternalLauncher.runSbt(projectDir, isolation, listOf("kettleDerive"))
        deriveResult.requireSuccess("sbt kettleDerive")

        val derivedJarDir = projectDir.resolve("target/kettle-derived")
        val derivedJar = derivedJarDir.resolve("kettle-dataenum-fixture-1.0-kettle-derived.jar")
        val derivedJarDirListing =
            if (Files.exists(derivedJarDir)) {
                Files.list(derivedJarDir).use { it.toList().joinToString("\n") }
            } else {
                "(directory does not exist: $derivedJarDir)"
            }
        assertTrue(
            Files.exists(derivedJar),
            "derived jar not found at $derivedJar. directory listing:\n$derivedJarDirListing",
        )

        val entries = ZipFile(derivedJar.toFile()).use { zip -> zip.stream().map { it.name }.toList() }
        assertTrue(
            entries.any { it.endsWith(".tasty") },
            "derived jar has no .tasty entry -- ConsumerMain did not run for real. entries: $entries",
        )
        assertTrue(entries.any { it == "kettle/dataenum/Money.class" }, "derived jar entries: $entries")

        assertTrue(
            deriveResult.output.contains("Kettle: derived "),
            "expected ConsumerMain's own banner line prefix 'Kettle: derived ' in the sbt kettleDerive output -- " +
                "direct proof the FORKED process, not something else, produced the jar. output:\n${deriveResult.output}",
        )
        val skipLines = deriveResult.output.lines().filter { it.contains("Kettle: skipped ") }

        val sha256 = LocalMavenRepoFixture.sha256(derivedJar)
        val evidence =
            buildString {
                appendLine("derived jar: $derivedJar")
                appendLine("sha256: $sha256")
                appendLine()
                appendLine(
                    "fork mechanism used: Fork.java (sbt.Fork, a genuine subprocess -- see SbtScratchProject.writeIsolationProbe's kettleDerive task)",
                )
                appendLine()
                appendLine("zip entries (sorted):")
                entries.sorted().forEach { appendLine(it) }
                appendLine()
                appendLine("skip lines recorded (data, not a failure, at this stage):")
                if (skipLines.isEmpty()) appendLine("(none)") else skipLines.forEach { appendLine(it) }
                appendLine()
                appendLine("--- sbt kettleDerive output ---")
                appendLine(deriveResult.output)
            }
        ExternalLauncher.recordEvidence("26-02-fc13-derived-jar-entries.txt", evidence)
    }
}

/**
 * kettle-consumer's OWN tool dependencies. None of these may appear on the host build's Compile or
 * Runtime fullClasspath. Deliberately NOT including bare "tasty": Scala 3 may legitimately supply
 * `tasty-core_3` via its own toolchain -- that case is measured and RECORDED separately below rather
 * than being silently tolerated or falsely failed.
 */
val TOOL_LEAK_DENYLIST =
    listOf(
        "asm-",
        "kotlin-metadata",
        "kettle-consumer",
        "kettle-metadata-frontend",
        "kettle-tasty-emitter",
        "kettle-mapper",
        "kettle-model",
    )

/** Shared by [SbtToolClasspathIsolationProbeTest] and [SbtHostileNeighborProbeTest] (same package). */
internal data class ToolClasspathResolution(val showOutput: String, val usedFallback: Boolean)

/** Publishes the real `dataEnumSealedFixture` jar into [fixtureRepoDir] -- identical across all Phase 26 probes. */
internal fun publishFixture(fixtureRepoDir: Path): Path {
    val fixtureJar =
        Path.of(
            requireNotNull(System.getProperty("kettle.dataEnumSealedFixture.jar")) {
                "kettle.dataEnumSealedFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            }.substringBefore(File.pathSeparatorChar),
        )
    return LocalMavenRepoFixture.publishJar(
        repoRoot = fixtureRepoDir,
        group = SbtScratchProject.FIXTURE_GROUP,
        artifact = SbtScratchProject.FIXTURE_NAME,
        version = SbtScratchProject.FIXTURE_VERSION,
        jar = fixtureJar,
    )
}

/**
 * Resolves the hidden-Ivy-config tool classpath via `show kettleToolClasspath`. If that genuinely fails
 * (26-VALIDATION.md FC-1.2 / 26-RESEARCH.md Open Question 1's "can sbt resolve a Gradle-published
 * unique-versioned snapshot from a file:// repo" risk), the FULL failing output is recorded as a first-class
 * finding, then the SAME [projectDir] is rewritten onto the fallback route (Gradle's own resolved
 * `kettleConsumerTool` jars pinned as literal `file(...)` entries) and retried once. Either route succeeding
 * satisfies FC-1.2; both failing surfaces the retry's own failure (never swallowed).
 */
internal fun resolveToolClasspath(
    projectDir: Path,
    isolation: Path,
    fixtureRepo: Path,
    kettleTestRepo: Path,
    kettleVersion: String,
    scalaVersion: String,
    kotlinVersion: String,
): ToolClasspathResolution {
    val first = ExternalLauncher.runSbt(projectDir, isolation, listOf("show kettleToolClasspath"))
    if (first.succeeded) {
        return ToolClasspathResolution(first.output, usedFallback = false)
    }

    ExternalLauncher.recordEvidence("26-02-fc12-snapshot-resolution-blocked.txt", first.output)

    SbtScratchProject.writeIsolationProbe(
        projectDir = projectDir,
        fixtureRepo = fixtureRepo,
        kettleTestRepo = kettleTestRepo,
        kettleVersion = kettleVersion,
        scalaVersion = scalaVersion,
        kotlinVersion = kotlinVersion,
        fallbackToolJars = ExternalLauncher.consumerToolClasspath(),
    )

    val retry = ExternalLauncher.runSbt(projectDir, isolation, listOf("show kettleToolClasspath"))
    retry.requireSuccess(
        "sbt show kettleToolClasspath (fallback route, after the coordinate route's recorded failure above)",
    )
    return ToolClasspathResolution(retry.output, usedFallback = true)
}

/**
 * `sbt export` prints ONLY the requested value, one line, with no `[info]`/`[success]` prefix -- so the
 * classpath line is the unique line matching a [File.pathSeparator]-joined absolute-`.jar`-path list.
 * Preferred over parsing combined `export`/`show` output from a single invocation (26-RESEARCH.md §"Code
 * Examples" step 6) because each [ExternalLauncher.runSbt] call here is single-purpose and unambiguous.
 */
internal fun extractClasspathLine(output: String): List<String> {
    val classpathLinePattern =
        Regex("""^/.*\.jar(${Regex.escape(File.pathSeparator)}/.*\.jar)*$""")
    val matches = output.lines().map { it.trim() }.filter { classpathLinePattern.matches(it) }
    check(matches.isNotEmpty()) {
        "no classpath-shaped line (a single ${File.pathSeparator}-joined absolute .jar list) found in sbt output:\n$output"
    }
    return matches.last().split(File.pathSeparatorChar).filter { it.isNotBlank() }
}
