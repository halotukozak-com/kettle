package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Phase 28 / MILL-01, ROADMAP SC1 -- the real-subprocess acceptance test for
 * [dev.kettle.mill.KettleClasspathOverride] wired via [dev.kettle.mill.KettleModule]: a bare
 * `ScalaModule with KettleModule` consumer with ONE header-import line and ONE trait mixin gets the
 * derived, `.tasty`-carrying jar substituted onto BOTH `compileClasspath` and `runClasspath` (confirmed
 * by inspecting the actual resolved classpath contents, never merely a successful compile), compiles a
 * TASTY-only Scala 3 construct (impossible via Java interop, so a green compile is direct evidence the
 * derived jar was used), and runs on a real forked JVM (rung-3 evidence).
 */
class MillPluginSubstitutionTest {
    /** `kettle-consumer` but NOT `kettle-consumer-support` -- the support jar legitimately IS present. */
    private val kettleConsumerNotSupport = Regex("kettle-consumer(?!-support)")

    @Test
    @Timeout(value = 30, unit = TimeUnit.MINUTES)
    fun `a bare KettleModule consumer gets the derived jar on BOTH compileClasspath and runClasspath and executes it on a real JVM`(
        @TempDir temp: Path,
    ) {
        val launcher = MillPluginFixture.millLauncher()
        val publish = MillPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))

        val projectDir = Files.createDirectories(temp.resolve("project"))
        MillPluginFixture.writeDataEnumConsumer(
            projectDir = projectDir,
            pluginRepo = publish.repo,
            publishedCoordinate = publish.coordinate,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        fun run(args: List<String>) = ExternalLauncher.runMill(
            projectDir = projectDir,
            isolation = isolation,
            args = args,
            extraFlags = listOf("--no-daemon"),
            timeoutMinutes = 30,
            launcher = launcher,
            extraEnv = extraEnv,
        )

        // Four SEPARATE, SEQUENTIAL Mill invocations sharing ONE isolation root -- never two at once.
        val compileCpResult = run(
            listOf("show", "probe.compileClasspath"),
        ).requireSuccess("mill show probe.compileClasspath")
        val runCpResult = run(listOf("show", "probe.runClasspath")).requireSuccess("mill show probe.runClasspath")
        val compileResult = run(listOf("probe.compile")).requireSuccess("mill probe.compile")
        val runResult = run(listOf("probe.run")).requireSuccess("mill probe.run")

        val compileCp = MillPluginFixture.resolveClasspathPaths(compileCpResult.output)
        val runCp = MillPluginFixture.resolveClasspathPaths(runCpResult.output)

        val compileDerived = assertSubstitutedClasspath(compileCp, "compileClasspath", kettleConsumerNotSupport)
        val runDerived = assertSubstitutedClasspath(runCp, "runClasspath", kettleConsumerNotSupport)

        // kotlin-stdlib byte-identity across BOTH targets, and NOT under either target's `.dest` --
        // i.e. it was passed through unchanged, never copied/derived (KotlinJarClassifier.isKotlinRuntimeJar).
        val compileStdlib = compileCp.filter { it.contains("kotlin-stdlib") && it.endsWith(".jar") }
        val runStdlib = runCp.filter { it.contains("kotlin-stdlib") && it.endsWith(".jar") }
        assertTrue(compileStdlib.isNotEmpty(), "kotlin-stdlib missing from compileClasspath: $compileCp")
        assertTrue(runStdlib.isNotEmpty(), "kotlin-stdlib missing from runClasspath: $runCp")
        compileStdlib.forEach {
            assertTrue(
                !it.contains(".dest"),
                "kotlin-stdlib entry on compileClasspath is under a .dest dir -- it was derived, not passed through: $it",
            )
        }
        runStdlib.forEach {
            assertTrue(
                !it.contains(".dest"),
                "kotlin-stdlib entry on runClasspath is under a .dest dir -- it was derived, not passed through: $it",
            )
        }
        val compileStdlibSha = LocalMavenRepoFixture.sha256(Path.of(compileStdlib.single()))
        val runStdlibSha = LocalMavenRepoFixture.sha256(Path.of(runStdlib.single()))
        assertEquals(
            compileStdlibSha,
            runStdlibSha,
            "kotlin-stdlib on compileClasspath ($compileStdlib) and runClasspath ($runStdlib) are not byte-identical",
        )

        val allOutputs = listOf(compileCpResult.output, runCpResult.output, compileResult.output, runResult.output)
        assertTrue(
            allOutputs.any { it.contains("Kettle: derived ") },
            "ConsumerMain's own banner 'Kettle: derived ' never appeared across the four mill invocations -- " +
                "compile output:\n${compileResult.output}\n\nrun output:\n${runResult.output}",
        )

        // Mill prefixes each line of task output with its own "[<taskId>] " marker (e.g. "[77] KETTLE-MILL-RUN=8"),
        // so a substring check (mirroring the sbt sister's assertion) is used rather than an exact-line match.
        assertTrue(
            runResult.output.contains("KETTLE-MILL-RUN=8"),
            "expected 'KETTLE-MILL-RUN=8' in the forked run output -- rung-3 real-JVM execution. output:\n${runResult.output}",
        )

        val buildMillText = Files.readString(projectDir.resolve("build.mill"))
        val header = "mill=${MillPluginFixture.MILL_VERSION} scala=$scalaVersion kettle=$kettleVersion\n\n"

        ExternalLauncher.recordMillEvidence(
            "28-02-mill01-compileclasspath.txt",
            header +
                "probe.compileClasspath entries:\n" + compileCp.joinToString("\n") +
                "\n\nidentified derived (TASTY-carrying) entry: ${compileDerived.absolutePath}\n" +
                "ORIGINAL kettle-dataenum-fixture-1.0.jar present: ${compileCp.any {
                    File(it).name == "kettle-dataenum-fixture-1.0.jar"
                }}\n" +
                "kotlin-stdlib entries: $compileStdlib\n" +
                "kotlin-stdlib sha256: $compileStdlibSha\n" +
                "tool-leak-denylist + tasty-core hits: ${toolLeakSummary(compileCp, kettleConsumerNotSupport)}\n" +
                "\n--- mill show probe.compileClasspath output ---\n${compileCpResult.output}\n",
        )
        ExternalLauncher.recordMillEvidence(
            "28-02-mill01-runclasspath.txt",
            header +
                "probe.runClasspath entries:\n" + runCp.joinToString("\n") +
                "\n\nidentified derived (TASTY-carrying) entry: ${runDerived.absolutePath}\n" +
                "ORIGINAL kettle-dataenum-fixture-1.0.jar present: ${runCp.any {
                    File(it).name == "kettle-dataenum-fixture-1.0.jar"
                }}\n" +
                "kotlin-stdlib entries: $runStdlib\n" +
                "kotlin-stdlib sha256: $runStdlibSha\n" +
                "tool-leak-denylist + tasty-core hits: ${toolLeakSummary(runCp, kettleConsumerNotSupport)}\n" +
                "\n--- mill show probe.runClasspath output ---\n${runCpResult.output}\n",
        )

        val compileDerivedEntries = ZipFile(compileDerived).use { zip -> zip.stream().map { it.name }.toList() }
        val runOutputEvidence =
            buildString {
                appendLine("--- build.mill ---")
                append(buildMillText)
                appendLine()
                appendLine("--- compileClasspath derived jar zip entries (sorted) ---")
                compileDerivedEntries.sorted().forEach { appendLine(it) }
                appendLine()
                appendLine("--- mill probe.compile output ---")
                appendLine(compileResult.output)
                appendLine("--- mill probe.run output ---")
                appendLine(runResult.output)
                appendLine("MILL-01 both-target substitution + rung-3 execution: PASS")
            }
        ExternalLauncher.recordMillEvidence("28-02-mill01-run-output.txt", runOutputEvidence)
    }
}

/**
 * MILL-01's classpath-content assertions for a single target ([targetName] = "compileClasspath" or
 * "runClasspath" -- log/evidence discrimination only): the original plain fixture jar is GONE, exactly
 * one entry is the derived (TASTY-carrying) jar (identified by CONTENT -- `kettle/dataenum/Money.class`
 * plus a `.tasty` entry -- never filename), that entry's path is rooted under a `.dest` directory
 * (PITFALLS #7, mirroring the Phase 26 measured `runClasspath.dest` shape), and zero
 * [TOOL_LEAK_DENYLIST] entries leaked (plus an explicit separate `tasty-core` absence check). Returns
 * the identified derived jar [File] for zip-entry evidence.
 */
private fun assertSubstitutedClasspath(
    cp: List<String>,
    targetName: String,
    kettleConsumerNotSupport: Regex,
): File {
    assertTrue(
        cp.none { File(it).name == "kettle-dataenum-fixture-1.0.jar" },
        "[$targetName] the ORIGINAL plain fixture jar is still on the classpath: $cp",
    )

    val derivedCandidates =
        cp.filter { it.endsWith(".jar") }
            .map { File(it) }
            .filter { f ->
                f.isFile &&
                    ZipFile(f).use { zip ->
                        val names = zip.stream().map { it.name }.toList()
                        names.contains("kettle/dataenum/Money.class") && names.any { it.endsWith(".tasty") }
                    }
            }
    assertEquals(
        1,
        derivedCandidates.size,
        "[$targetName] expected exactly one derived (TASTY-carrying) jar on the classpath, found " +
            "${derivedCandidates.size}: ${derivedCandidates.map { it.name }} -- full classpath: $cp",
    )
    val derivedJar = derivedCandidates.single()

    assertTrue(
        derivedJar.path.contains(".dest"),
        "[$targetName] the derived jar's path is not rooted under a .dest directory (PITFALLS #7): ${derivedJar.path}",
    )

    for (denied in TOOL_LEAK_DENYLIST) {
        val hits =
            if (denied == "kettle-consumer") {
                cp.filter { kettleConsumerNotSupport.containsMatchIn(it) }
            } else {
                cp.filter { it.contains(denied) }
            }
        assertEquals(
            0,
            hits.size,
            "[$targetName] TOOL_LEAK_DENYLIST entry '$denied' leaked onto the classpath: $hits",
        )
    }
    assertEquals(
        0,
        cp.count { it.contains("tasty-core") },
        "[$targetName] tasty-core leaked onto the classpath: ${cp.filter { it.contains("tasty-core") }}",
    )

    return derivedJar
}

private fun toolLeakSummary(cp: List<String>, kettleConsumerNotSupport: Regex,): String {
    val findings = StringBuilder()
    for (denied in TOOL_LEAK_DENYLIST) {
        val hits = if (denied ==
            "kettle-consumer"
        ) {
            cp.filter { kettleConsumerNotSupport.containsMatchIn(it) }
        } else {
            cp.filter { it.contains(denied) }
        }
        if (hits.isNotEmpty()) findings.append("$denied -> $hits; ")
    }
    val tastyCoreHits = cp.filter { it.contains("tasty-core") }
    if (tastyCoreHits.isNotEmpty()) findings.append("tasty-core -> $tastyCoreHits; ")
    return if (findings.isEmpty()) "(none)" else findings.toString()
}
