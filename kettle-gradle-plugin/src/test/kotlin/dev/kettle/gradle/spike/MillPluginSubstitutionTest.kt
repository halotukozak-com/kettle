package dev.kettle.gradle.spike

import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real-subprocess acceptance test for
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
            extraFlags = ["--no-daemon"],
            timeoutMinutes = 30,
            launcher = launcher,
            extraEnv = extraEnv,
        )

        // Four SEPARATE, SEQUENTIAL Mill invocations sharing ONE isolation root -- never two at once.
        val compileCpResult = run(
            ["show", "probe.compileClasspath"],
        ).requireSuccess("mill show probe.compileClasspath")
        val runCpResult = run(["show", "probe.runClasspath"]).requireSuccess("mill show probe.runClasspath")
        val compileResult = run(["probe.compile"]).requireSuccess("mill probe.compile")
        val runResult = run(["probe.run"]).requireSuccess("mill probe.run")

        val compileCp = MillPluginFixture.resolveClasspathPaths(compileCpResult.output)
        val runCp = MillPluginFixture.resolveClasspathPaths(runCpResult.output)

        val compileDerived = assertSubstitutedClasspath(compileCp, "compileClasspath", kettleConsumerNotSupport)
        val runDerived = assertSubstitutedClasspath(runCp, "runClasspath", kettleConsumerNotSupport)

        // kotlin-stdlib byte-identity across BOTH targets, and NOT under either target's `.dest` --
        // i.e. it was passed through unchanged, never copied/derived (KotlinJarClassifier.isKotlinRuntimeJar).
        val compileStdlib = compileCp.filter { "kotlin-stdlib" in it && it.endsWith(".jar") }
        val runStdlib = runCp.filter { "kotlin-stdlib" in it && it.endsWith(".jar") }
        withClue("kotlin-stdlib missing from compileClasspath: $compileCp") {
            compileStdlib.shouldNotBeEmpty()
        }
        withClue("kotlin-stdlib missing from runClasspath: $runCp") {
            runStdlib.shouldNotBeEmpty()
        }
        compileStdlib.forEach {
            withClue(
                "kotlin-stdlib entry on compileClasspath is under a .dest dir -- it was derived, not passed through: $it",
            ) {
                it shouldNotContain ".dest"
            }
        }
        runStdlib.forEach {
            withClue(
                "kotlin-stdlib entry on runClasspath is under a .dest dir -- it was derived, not passed through: $it",
            ) {
                it shouldNotContain ".dest"
            }
        }
        val compileStdlibSha = LocalMavenRepoFixture.sha256(Path.of(compileStdlib.single()))
        val runStdlibSha = LocalMavenRepoFixture.sha256(Path.of(runStdlib.single()))
        withClue(
            "kotlin-stdlib on compileClasspath ($compileStdlib) and runClasspath ($runStdlib) are not byte-identical",
        ) {
            runStdlibSha shouldBe compileStdlibSha
        }

        val allOutputs = [compileCpResult.output, runCpResult.output, compileResult.output, runResult.output]
        withClue(
            "ConsumerMain's own banner 'Kettle: derived ' never appeared across the four mill invocations -- " +
                "compile output:\n${compileResult.output}\n\nrun output:\n${runResult.output}",
        ) {
            allOutputs shouldExist { "Kettle: derived " in it }
        }

        // Mill prefixes each line of task output with its own "[<taskId>] " marker (e.g. "[77] KETTLE-MILL-RUN=8"),
        // so a substring check (mirroring the sbt sister's assertion) is used rather than an exact-line match.
        withClue(
            "expected 'KETTLE-MILL-RUN=8' in the forked run output -- rung-3 real-JVM execution. output:\n${runResult.output}",
        ) {
            runResult.output shouldContain "KETTLE-MILL-RUN=8"
        }

        val buildMillText = Files.readString(projectDir.resolve("build.mill"))
        val header = "mill=${MillPluginFixture.MILL_VERSION} scala=$scalaVersion kettle=$kettleVersion\n\n"

        ExternalLauncher.recordMillEvidence(
            "28-02-mill01-compileclasspath.txt",
            header +
                "probe.compileClasspath entries:\n" + compileCp.joinToString("\n") +
                "\n\nidentified derived (TASTY-carrying) entry: ${compileDerived.absolutePath}\n" +
                "ORIGINAL kettle-dataenum-fixture-1.0.jar present: ${
                    compileCp.any {
                        File(it).name == "kettle-dataenum-fixture-1.0.jar"
                    }
                }\n" +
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
                "ORIGINAL kettle-dataenum-fixture-1.0.jar present: ${
                    runCp.any {
                        File(it).name == "kettle-dataenum-fixture-1.0.jar"
                    }
                }\n" +
                "kotlin-stdlib entries: $runStdlib\n" +
                "kotlin-stdlib sha256: $runStdlibSha\n" +
                "tool-leak-denylist + tasty-core hits: ${toolLeakSummary(runCp, kettleConsumerNotSupport)}\n" +
                "\n--- mill show probe.runClasspath output ---\n${runCpResult.output}\n",
        )

        val compileDerivedEntries = ZipFile(compileDerived).names
        val runOutputEvidence = buildString {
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
 * The classpath-content assertions for a single target ([targetName] = "compileClasspath" or
 * "runClasspath" -- log/evidence discrimination only): the original plain fixture jar is GONE, exactly
 * one entry is the derived (TASTY-carrying) jar (identified by CONTENT -- `kettle/dataenum/Money.class`
 * plus a `.tasty` entry -- never filename), that entry's path is rooted under a `.dest` directory
 * (mirroring the measured `runClasspath.dest` shape), and zero
 * [TOOL_LEAK_DENYLIST] entries leaked (plus an explicit separate `tasty-core` absence check). Returns
 * the identified derived jar [File] for zip-entry evidence.
 */
private fun assertSubstitutedClasspath(
    cp: List<String>,
    targetName: String,
    kettleConsumerNotSupport: Regex,
): File {
    withClue("[$targetName] the ORIGINAL plain fixture jar is still on the classpath: $cp") {
        cp.filter { File(it).name == "kettle-dataenum-fixture-1.0.jar" }.shouldBeEmpty()
    }

    val derivedCandidates = cp
        .filter { it.endsWith(".jar") }
        .map { File(it) }
        .filter { f ->
            f.isFile &&
                ZipFile(f).use { zip ->
                    val names = zip.names
                    "kettle/dataenum/Money.class" in names && names.any { it.endsWith(".tasty") }
                }
        }
    withClue(
        "[$targetName] expected exactly one derived (TASTY-carrying) jar on the classpath, found " +
            "${derivedCandidates.size}: ${derivedCandidates.map { it.name }} -- full classpath: $cp",
    ) {
        derivedCandidates shouldHaveSize 1
    }
    val derivedJar = derivedCandidates.single()

    withClue(
        "[$targetName] the derived jar's path is not rooted under a .dest directory (PITFALLS #7): ${derivedJar.path}",
    ) {
        derivedJar.path shouldContain ".dest"
    }

    for (denied in TOOL_LEAK_DENYLIST) {
        val hits = if (denied == "kettle-consumer") {
            cp.filter { kettleConsumerNotSupport.containsMatchIn(it) }
        } else {
            cp.filter { denied in it }
        }
        withClue("[$targetName] TOOL_LEAK_DENYLIST entry '$denied' leaked onto the classpath: $hits") {
            hits shouldHaveSize 0
        }
    }
    withClue("[$targetName] tasty-core leaked onto the classpath: ${cp.filter { "tasty-core" in it }}") {
        cp.count { "tasty-core" in it } shouldBe 0
    }

    return derivedJar
}

private fun toolLeakSummary(cp: List<String>, kettleConsumerNotSupport: Regex): String {
    val findings = StringBuilder()
    for (denied in TOOL_LEAK_DENYLIST) {
        val hits = if (denied == "kettle-consumer") {
            cp.filter { kettleConsumerNotSupport.containsMatchIn(it) }
        } else {
            cp.filter { denied in it }
        }
        if (hits.isNotEmpty()) findings.append("$denied -> $hits; ")
    }
    val tastyCoreHits = cp.filter { "tasty-core" in it }
    if (tastyCoreHits.isNotEmpty()) findings.append("tasty-core -> $tastyCoreHits; ")
    return if (findings.isEmpty()) "(none)" else findings.toString()
}
