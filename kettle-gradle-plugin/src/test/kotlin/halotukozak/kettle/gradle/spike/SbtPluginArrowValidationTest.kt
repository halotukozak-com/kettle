package halotukozak.kettle.gradle.spike

import halotukozak.kettle.consumer.support.testing.shouldCarryTastyAttribute
import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import halotukozak.kettle.gradle.testing.shouldNotLeakToolEntry
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The sbt-delivery analogue of the Gradle bar ([halotukozak.kettle.gradle.ArrowTransformAcceptanceTest]): a real,
 * from-scratch sbt project with ONE `addSbtPlugin(...)` line resolves the REAL published `io.arrow-kt`
 * Arrow from Maven Central (zero Kettle involvement in Arrow's own build), receives a Kettle-derived,
 * TASTY-carrying jar on BOTH the `Compile` and `Runtime` fullClasspath, compiles Arrow's
 * `Either`/`Option`/`Ior` exhaustive matching, declaration-site variance and `Either.swap()`, and EXECUTES
 * on a real forked JVM printing the exact [KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT] string
 * -- rung-3 evidence, never `.compile()`-success alone.
 *
 * Kotlin-fidelity itself is NOT re-validated here -- this test is scoped to sbt-delivery correctness only,
 * exactly mirroring the Gradle precedent's own scope (the `X.right()`/`X.left()` package-facade surface is
 * deliberately not re-exercised there either).
 */
@Tag("external-launcher")
class SbtPluginArrowValidationTest {
    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `real published Arrow consumed through only the new sbt plugin compiles and executes on a real JVM`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val pluginRepo = SbtPluginFixture.publishOnce()
        val glueRepo = temp.resolve("glue-repo").also { SbtPluginFixture.publishArrowGlue(it) }

        val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        val kettleVersion = System.getProperty("kettle.version").shouldNotBeNull()

        val projectDir = Files.createDirectories(temp.resolve("project"))
        SbtPluginFixture.writeArrowConsumer(projectDir, pluginRepo, glueRepo, scalaVersion)

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        // Four SEPARATE, SEQUENTIAL sbt invocations sharing ONE isolation root -- never two at once.
        // If the primary io.arrow-kt:arrow-core-jvm:2.2.3 coordinate does not resolve, fall back to the
        // plain io.arrow-kt:arrow-core:2.2.3 coordinate and retry from scratch -- either way, "real
        // published, resolved from Central" is the whole point of the bar, never a vendored local copy.
        var arrowCoordinateUsed = KettleConsumerSampleProject.ARROW_CORE_JVM_COORDINATE
        var exportCompileResult = ExternalLauncher.runSbt(
            projectDir,
            isolation,
            ["export Compile / fullClasspath"],
            timeoutMinutes = 35,
            extraEnv = extraEnv,
        )
        if (!exportCompileResult.succeeded) {
            ExternalLauncher.recordDeliveryEvidence(
                "27-04-sbt04-arrow-core-jvm-resolve-failure.txt",
                exportCompileResult.output,
            )
            arrowCoordinateUsed = KettleConsumerSampleProject.ARROW_CORE_COORDINATE
            SbtPluginFixture.writeArrowConsumer(
                projectDir,
                pluginRepo,
                glueRepo,
                scalaVersion,
                arrowCoreCoordinate = arrowCoordinateUsed,
            )
            exportCompileResult = ExternalLauncher
                .runSbt(
                    projectDir,
                    isolation,
                    ["export Compile / fullClasspath"],
                    timeoutMinutes = 35,
                    extraEnv = extraEnv,
                ).requireSuccess("sbt export Compile / fullClasspath (fallback coordinate $arrowCoordinateUsed)")
        }

        val exportRuntimeResult = ExternalLauncher
            .runSbt(
                projectDir,
                isolation,
                ["export Runtime / fullClasspath"],
                timeoutMinutes = 35,
                extraEnv = extraEnv,
            ).requireSuccess("sbt export Runtime / fullClasspath")
        val compileResult = ExternalLauncher
            .runSbt(
                projectDir,
                isolation,
                ["compile"],
                timeoutMinutes = 35,
                extraEnv = extraEnv,
            ).requireSuccess("sbt compile")
        val runResult = ExternalLauncher
            .runSbt(
                projectDir,
                isolation,
                ["run"],
                timeoutMinutes = 35,
                extraEnv = extraEnv,
            ).requireSuccess("sbt run")

        val compileCp = extractClasspathLine(exportCompileResult.output)
        val runtimeCp = extractClasspathLine(exportRuntimeResult.output)

        val kotlinStdlibProbeJar = Path.of(
            System
                .getProperty("kettle.arrowStdlibProbe.jar")
                .shouldNotBeNull()
                .substringBefore(File.pathSeparatorChar),
        )
        withClue("the probe jar must be the stdlib version the sbt fixture pins") {
            kotlinStdlibProbeJar.fileName.toString() shouldEqual
                "kotlin-stdlib-${KettleConsumerSampleProject.ARROW_STDLIB_COORDINATE.substringAfterLast(':')}.jar"
        }
        val kotlinStdlibSha256 = LocalMavenRepoFixture.sha256(kotlinStdlibProbeJar)

        val compileFindings = assertArrowClasspath(compileCp, "Compile", kotlinStdlibSha256)
        val runtimeFindings = assertArrowClasspath(runtimeCp, "Runtime", kotlinStdlibSha256)

        withClue(
            "expected 'KETTLE-SBT-ARROW=${KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT}' in the " +
                "forked run output -- rung-3 real-JVM execution against the v0.3 Gradle precedent's exact " +
                "expected string. output:\n${runResult.output}",
        ) {
            runResult.output shouldContain "KETTLE-SBT-ARROW=" + KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT
        }

        // A "Kettle: skipped " line for an Arrow class would mean ConsumerMain's roots were missing an
        // Arrow sibling or kotlin-stdlib -- record, never silently ignore, every such line across all
        // four invocations.
        val allOutputs = [
            exportCompileResult.output,
            exportRuntimeResult.output,
            compileResult.output,
            runResult.output,
        ]
        val skipLines = allOutputs.flatMap { it.lines() }.filter { "Kettle: skipped " in it }.distinct()

        val sbt04MainVerdict = compileFindings.tastyCarrying && runtimeFindings.tastyCarrying &&
            compileFindings.originalAbsent && runtimeFindings.originalAbsent &&
            compileFindings.toolLeakFree && runtimeFindings.toolLeakFree &&
            compileFindings.kotlinStdlibMatch && runtimeFindings.kotlinStdlibMatch
        val sbt04OutputVerdict =
            "KETTLE-SBT-ARROW=" + KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT in runResult.output

        val header = "sbt=${SbtPluginFixture.SBT_1X} scala=$scalaVersion kettle=$kettleVersion " +
            "arrowCoordinate=$arrowCoordinateUsed\n\n"
        val buildSbtText = Files.readString(projectDir.resolve("build.sbt"))
        val pluginsSbtText = Files.readString(projectDir.resolve("project/plugins.sbt"))

        val evidence = buildString {
            append(header)
            appendLine("--- build.sbt ---")
            append(buildSbtText)
            appendLine("--- project/plugins.sbt ---")
            append(pluginsSbtText)
            appendLine()
            appendLine("COMPILE FULLCLASSPATH")
            compileCp.forEach { appendLine(it) }
            appendLine("COMPILE FULLCLASSPATH END")
            appendLine()
            appendLine("RUNTIME FULLCLASSPATH")
            runtimeCp.forEach { appendLine(it) }
            appendLine("RUNTIME FULLCLASSPATH END")
            appendLine()
            appendLine("--- Compile-scope derived Arrow entry ---")
            appendLine("path: ${compileFindings.derivedEntryPath}")
            appendLine("sha256: ${compileFindings.derivedEntrySha256}")
            appendLine(
                "arrow/core/Either.class carries TASTY: ${if (compileFindings.tastyCarrying) "yes" else "no"}",
            )
            appendLine()
            appendLine("--- Runtime-scope derived Arrow entry ---")
            appendLine("path: ${runtimeFindings.derivedEntryPath}")
            appendLine("sha256: ${runtimeFindings.derivedEntrySha256}")
            appendLine(
                "arrow/core/Either.class carries TASTY: ${if (runtimeFindings.tastyCarrying) "yes" else "no"}",
            )
            appendLine()
            appendLine("--- Arrow sibling derive-vs-passthrough map (RECORDED, not asserted) ---")
            appendLine("Compile: ${compileFindings.siblingOutcome}")
            appendLine("Runtime: ${runtimeFindings.siblingOutcome}")
            appendLine()
            appendLine("--- kotlin-stdlib pass-through ---")
            appendLine("probe jar sha256: $kotlinStdlibSha256")
            appendLine(
                "kotlin-stdlib sha256 match: " +
                    if (compileFindings.kotlinStdlibMatch && runtimeFindings.kotlinStdlibMatch) "yes" else "no",
            )
            appendLine()
            appendLine("--- Kettle: skipped lines (data, not a failure by itself) ---")
            if (skipLines.isEmpty()) appendLine("(none)") else skipLines.forEach { appendLine(it) }
            appendLine()
            appendLine("--- sbt export Compile / fullClasspath output ---")
            appendLine(exportCompileResult.output)
            appendLine("--- sbt export Runtime / fullClasspath output ---")
            appendLine(exportRuntimeResult.output)
            appendLine("--- sbt compile output ---")
            appendLine(compileResult.output)
            appendLine("--- sbt run output ---")
            appendLine(runResult.output)
            appendLine(
                "SBT-04 real published Arrow via only addSbtPlugin: " +
                    if (sbt04MainVerdict) "PASS" else "FAIL",
            )
            appendLine(
                "SBT-04 executed output matches the v0.3 Gradle precedent byte-for-byte: " +
                    if (sbt04OutputVerdict) "PASS" else "FAIL",
            )
        }
        ExternalLauncher.recordDeliveryEvidence("27-04-sbt04-arrow.txt", evidence)

        withClue("SBT-04 classpath-content bar failed -- see committed evidence for detail") {
            sbt04MainVerdict.shouldBeTrue()
        }
        withClue("SBT-04 executed-output bar failed -- see committed evidence for detail") {
            sbt04OutputVerdict.shouldBeTrue()
        }
    }
}

/** kettle-consumer's own tool jars; a class-content marker unique to each Arrow sibling artifact --
 *  needed because, unlike Gradle's `<originalName>-kettle-derived.jar` naming, a DERIVED sbt classpath
 *  entry's filename is content-hash-based (`<sha256>-<kettleVersion>-<scalaVersion>.jar`) and carries no
 *  trace of the original artifact name, so sibling identification must be by CONTENT (a class only that
 *  artifact carries), never by filename, on the derived side. Either outcome (derived or passed-through)
 *  is acceptable -- RECORDED, never asserted. */
private val ARROW_SIBLING_MARKERS = linkedMapOf(
    "arrow-atomic-jvm" to "arrow/atomic/AtomicKt.class",
    "arrow-annotations-jvm" to "arrow/optics/OpticsTarget.class",
    "arrow-exception-utils-jvm" to "arrow/core/NonFatalKt.class",
)

/**
 * RECORDS (never asserts) whether each Arrow sibling artifact was derived or passed through on [cp]:
 * "passed-through" if the ORIGINAL filename is still present, else "derived" if a content-hash-named
 * entry carries that sibling's marker class, else "absent".
 */
private fun recordArrowSiblingOutcomes(cp: List<String>): Map<String, String> {
    val jarPaths = cp.filter { it.endsWith(".jar") }.map { File(it) }
    return ARROW_SIBLING_MARKERS.mapValues { [artifactName, markerClass] ->
        when {
            cp.any { artifactName in it } -> "passed-through"
            jarPaths.any { f -> f.isFile && ZipFile(f).use { zip -> zip.getEntry(markerClass) != null } } -> "derived"
            else -> "absent"
        }
    }
}

/** Per-scope findings from [assertArrowClasspath], carried into the committed evidence file. */
private class ArrowScopeFindings(
    val derivedEntryPath: String,
    val derivedEntrySha256: String,
    val tastyCarrying: Boolean,
    val originalAbsent: Boolean,
    val toolLeakFree: Boolean,
    val kotlinStdlibMatch: Boolean,
    val siblingOutcome: Map<String, String>,
)

/**
 * Classpath-content assertions for a single scope ([scopeName] = "Compile" or "Runtime" -- log/evidence
 * discrimination only). The substituted Arrow entry is identified by CONTENT (the cache filename
 * carries no artifact name): the unique entry whose zip contains `arrow/core/Either.class`.
 */
private fun assertArrowClasspath(
    cp: List<String>,
    scopeName: String,
    kotlinStdlibSha256: String,
): ArrowScopeFindings {
    val jarPaths = cp.filter { it.endsWith(".jar") }.map { File(it) }

    val arrowCoreCandidates = jarPaths.filter { f ->
        f.isFile &&
            ZipFile(f).use { zip -> zip.getEntry("arrow/core/Either.class") != null }
    }
    withClue(
        "[$scopeName] expected exactly one entry carrying arrow/core/Either.class, found " +
            "${arrowCoreCandidates.size}: ${arrowCoreCandidates.map { it.name }} -- full classpath: $cp",
    ) {
        arrowCoreCandidates shouldHaveSize 1
    }
    val derivedArrowCore = arrowCoreCandidates.single()

    val eitherClassBytes = withClue("no arrow/core/Either.class in $derivedArrowCore") {
        ZipFile(derivedArrowCore).getBytes("arrow/core/Either.class").shouldNotBeNull()
    }
    val tastyCarrying = "TASTY" in eitherClassBytes.toString(StandardCharsets.ISO_8859_1)
    eitherClassBytes.shouldCarryTastyAttribute()

    val originalAbsent = cp.none { it.endsWith("arrow-core-jvm-2.2.3.jar") }
    withClue("[$scopeName] the ORIGINAL arrow-core-jvm-2.2.3.jar is still on the classpath: $cp") {
        originalAbsent.shouldBeTrue()
    }

    val kotlinStdlibEntries = cp.filter { "kotlin-stdlib" in it }
    withClue("[$scopeName] kotlin-stdlib missing from classpath: $cp") {
        kotlinStdlibEntries.shouldNotBeEmpty()
    }
    var kotlinStdlibMatch = true
    kotlinStdlibEntries.forEach { entry ->
        val sha = LocalMavenRepoFixture.sha256(Path.of(entry))
        if (sha != kotlinStdlibSha256) kotlinStdlibMatch = false
        withClue(
            "[$scopeName] kotlin-stdlib entry $entry is not byte-identical to the probe jar -- " +
                "KotlinJarClassifier.isKotlinRuntimeJar did not pass it through unchanged",
        ) {
            sha shouldEqual kotlinStdlibSha256
        }
    }

    var toolLeakFree = true
    for (denied in TOOL_LEAK_DENYLIST) {
        val hits = cp.filter { denied in it }
        if (hits.isNotEmpty()) toolLeakFree = false
        hits.shouldNotLeakToolEntry(denied, "[$scopeName] the classpath")
    }

    val siblingOutcome = recordArrowSiblingOutcomes(cp)

    return ArrowScopeFindings(
        derivedEntryPath = derivedArrowCore.absolutePath,
        derivedEntrySha256 = LocalMavenRepoFixture.sha256(derivedArrowCore.toPath()),
        tastyCarrying = tastyCarrying,
        originalAbsent = originalAbsent,
        toolLeakFree = toolLeakFree,
        kotlinStdlibMatch = kotlinStdlibMatch,
        siblingOutcome = siblingOutcome,
    )
}
