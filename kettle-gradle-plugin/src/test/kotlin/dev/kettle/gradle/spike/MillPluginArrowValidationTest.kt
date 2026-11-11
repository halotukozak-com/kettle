package dev.kettle.gradle.spike

import dev.kettle.gradle.support.KettleConsumerSampleProject
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The Mill-delivery analogue of [dev.kettle.gradle.ArrowTransformAcceptanceTest] /
 * [SbtPluginArrowValidationTest]: a real, from-scratch Mill module with ONE header-import line and ONE
 * `KettleModule` mixin resolves the REAL published `io.arrow-kt` Arrow from Maven Central (zero Kettle
 * involvement in Arrow's own build), receives a Kettle-derived, TASTY-carrying jar on BOTH
 * `compileClasspath` and `runClasspath`, compiles Arrow's `Either`/`Option`/`Ior` exhaustive matching,
 * declaration-site variance and `Either.swap()`, and EXECUTES on a real forked JVM printing the exact
 * [KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT] string that the Gradle/sbt precedents also
 * assert -- rung-3 evidence, never a typecheck-only proof.
 *
 * Kotlin-fidelity itself is NOT re-validated here -- this test is scoped to Mill-delivery correctness
 * only, exactly mirroring the Gradle/sbt precedents' own scope (the `X.right()`/`X.left()` package-facade
 * surface is deliberately not re-exercised here either).
 */
class MillPluginArrowValidationTest {
    /** `kettle-consumer` but NOT `kettle-consumer-support` -- the support jar legitimately IS present. */
    private val kettleConsumerNotSupport = Regex("kettle-consumer(?!-support)")

    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `real published Arrow consumed through only the KettleModule mixin compiles and executes on a real JVM`(
        @TempDir temp: Path,
    ) {
        val launcher = runCatching { MillPluginFixture.millLauncher() }
            .getOrElse { e ->
                Assumptions.assumeTrue(false, "mill-dist 1.0.6 bootstrap is offline-blocked: ${e.message}")
                error("unreachable")
            }

        val publish = MillPluginFixture.publishOnce()
        val glueRepo = temp.resolve("glue-repo").also { MillPluginFixture.publishArrowGlue(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))

        val projectDir = Files.createDirectories(temp.resolve("project"))
        var arrowCoordinateUsed = KettleConsumerSampleProject.ARROW_CORE_JVM_COORDINATE
        MillPluginFixture.writeArrowConsumer(projectDir, publish.repo, publish.coordinate, glueRepo, scalaVersion)

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        fun run(args: List<String>) = ExternalLauncher.runMill(
            projectDir = projectDir,
            isolation = isolation,
            args = args,
            extraFlags = ["--no-daemon"],
            timeoutMinutes = 35,
            launcher = launcher,
            extraEnv = extraEnv,
        )

        // Four SEPARATE, SEQUENTIAL Mill invocations sharing ONE isolation root -- never two at once.
        // If the primary io.arrow-kt:arrow-core-jvm:2.2.3 coordinate does not resolve, fall back to the
        // plain io.arrow-kt:arrow-core:2.2.3 coordinate and retry from scratch -- either way, "real
        // published, resolved from Central" is the whole point of the bar, never a vendored local copy.
        var compileCpResult = run(["show", "probe.compileClasspath"])
        if (!compileCpResult.succeeded) {
            ExternalLauncher.recordMillEvidence(
                "28-05-mill03-arrow-core-jvm-resolve-failure.txt",
                compileCpResult.output,
            )
            arrowCoordinateUsed = KettleConsumerSampleProject.ARROW_CORE_COORDINATE
            MillPluginFixture.writeArrowConsumer(
                projectDir,
                publish.repo,
                publish.coordinate,
                glueRepo,
                scalaVersion,
                arrowCoreCoordinate = arrowCoordinateUsed,
            )
            compileCpResult = run(["show", "probe.compileClasspath"])
                .requireSuccess("mill show probe.compileClasspath (fallback coordinate $arrowCoordinateUsed)")
        }
        val runCpResult = run(["show", "probe.runClasspath"]).requireSuccess("mill show probe.runClasspath")
        val compileResult = run(["probe.compile"]).requireSuccess("mill probe.compile")
        val runResult = run(["probe.run"]).requireSuccess("mill probe.run")

        val compileCp = MillPluginFixture.resolveClasspathPaths(compileCpResult.output)
        val runCp = MillPluginFixture.resolveClasspathPaths(runCpResult.output)

        val kotlinStdlibProbeJar = Path.of(
            requireNotNull(System.getProperty("kettle.kotlinStdlibProbe.jar"))
                .substringBefore(File.pathSeparatorChar),
        )
        val kotlinStdlibSha256 = LocalMavenRepoFixture.sha256(kotlinStdlibProbeJar)

        val compileFindings =
            assertMillArrowClasspath(compileCp, "compileClasspath", kotlinStdlibSha256, kettleConsumerNotSupport)
        val runFindings = assertMillArrowClasspath(runCp, "runClasspath", kotlinStdlibSha256, kettleConsumerNotSupport)

        withClue(
            "expected 'KETTLE-MILL-ARROW=${KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT}' in the " +
                "forked run output -- rung-3 real-JVM execution against the v1.2 Gradle / SBT-04 precedent's " +
                "exact expected string. output:\n${runResult.output}",
        ) {
            runResult.output shouldContain "KETTLE-MILL-ARROW=" + KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT
        }

        // A "Kettle: skipped " line for an Arrow class would mean ConsumerMain's roots were missing an
        // Arrow sibling or kotlin-stdlib -- record, never silently ignore, every such line across all four
        // invocations.
        val allOutputs = [compileCpResult.output, runCpResult.output, compileResult.output, runResult.output]
        val skipLines = allOutputs.flatMap { it.lines() }.filter { "Kettle: skipped " in it }.distinct()

        val mill03MainVerdict = compileFindings.tastyCarrying && runFindings.tastyCarrying &&
            compileFindings.originalAbsent && runFindings.originalAbsent &&
            compileFindings.toolLeakFree && runFindings.toolLeakFree &&
            compileFindings.kotlinStdlibMatch && runFindings.kotlinStdlibMatch &&
            compileFindings.destRooted && runFindings.destRooted
        val mill03OutputVerdict =
            "KETTLE-MILL-ARROW=" + KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT in runResult.output

        val buildMillText = Files.readString(projectDir.resolve("build.mill"))
        val header = "mill=${MillPluginFixture.MILL_VERSION} scala=$scalaVersion kettle=$kettleVersion " +
            "arrowCoordinate=$arrowCoordinateUsed\n\n"

        val evidence = buildString {
            append(header)
            appendLine("--- build.mill ---")
            append(buildMillText)
            appendLine()
            appendLine("COMPILE CLASSPATH")
            for (it in compileCp) {
                appendLine(it)
            }
            appendLine("COMPILE CLASSPATH END")
            appendLine()
            appendLine("RUN CLASSPATH")
            for (it in runCp) {
                appendLine(it)
            }
            appendLine("RUN CLASSPATH END")
            appendLine()
            appendLine("--- compileClasspath derived Arrow entry ---")
            appendLine("path: ${compileFindings.derivedEntryPath}")
            appendLine("sha256: ${compileFindings.derivedEntrySha256}")
            appendLine(
                "arrow/core/Either.class carries TASTY: ${if (compileFindings.tastyCarrying) "yes" else "no"}",
            )
            appendLine()
            appendLine("--- runClasspath derived Arrow entry ---")
            appendLine("path: ${runFindings.derivedEntryPath}")
            appendLine("sha256: ${runFindings.derivedEntrySha256}")
            appendLine("arrow/core/Either.class carries TASTY: ${if (runFindings.tastyCarrying) "yes" else "no"}")
            appendLine()
            appendLine("--- Arrow sibling derive-vs-passthrough map (RECORDED, not asserted) ---")
            appendLine("compileClasspath: ${compileFindings.siblingOutcome}")
            appendLine("runClasspath: ${runFindings.siblingOutcome}")
            appendLine()
            appendLine("--- kotlin-stdlib pass-through ---")
            appendLine("probe jar sha256: $kotlinStdlibSha256")
            appendLine(
                "kotlin-stdlib sha256 match: " +
                    if (compileFindings.kotlinStdlibMatch && runFindings.kotlinStdlibMatch) "yes" else "no",
            )
            appendLine()
            appendLine("--- Kettle: skipped lines (data, not a failure by itself) ---")
            if (skipLines.isEmpty()) {
                appendLine("(none)")
            } else {
                for (it in skipLines) {
                    appendLine(it)
                }
            }
            appendLine()
            appendLine("--- mill show probe.compileClasspath output ---")
            appendLine(compileCpResult.output)
            appendLine("--- mill show probe.runClasspath output ---")
            appendLine(runCpResult.output)
            appendLine("--- mill probe.compile output ---")
            appendLine(compileResult.output)
            appendLine("--- mill probe.run output ---")
            appendLine(runResult.output)
            appendLine(
                "MILL-03 real published Arrow via only KettleModule: " +
                    if (mill03MainVerdict) "PASS" else "FAIL",
            )
            appendLine(
                "MILL-03 executed output matches the v1.2 Gradle / SBT-04 precedent byte-for-byte: " +
                    if (mill03OutputVerdict) "PASS" else "FAIL",
            )
        }
        ExternalLauncher.recordMillEvidence("28-05-mill03-arrow.txt", evidence)

        withClue("MILL-03 classpath-content bar failed -- see committed evidence for detail") {
            mill03MainVerdict.shouldBeTrue()
        }
        withClue("MILL-03 executed-output bar failed -- see committed evidence for detail") {
            mill03OutputVerdict.shouldBeTrue()
        }
    }
}

/** Class-content marker unique to each Arrow sibling artifact -- needed because, unlike Gradle's
 *  `<originalName>-kettle-derived.jar` naming, a DERIVED Mill classpath entry's filename carries no trace
 *  of the original artifact name, so sibling identification must be by CONTENT (a class only that
 *  artifact carries), never by filename, on the derived side. Either outcome (derived or passed-through)
 *  is acceptable -- RECORDED, never asserted, mirroring [SbtPluginArrowValidationTest]'s own identical
 *  map. */
private val MILL_ARROW_SIBLING_MARKERS = linkedMapOf(
    "arrow-atomic-jvm" to "arrow/atomic/AtomicKt.class",
    "arrow-annotations-jvm" to "arrow/optics/OpticsTarget.class",
    "arrow-exception-utils-jvm" to "arrow/core/NonFatalKt.class",
)

/**
 * RECORDS (never asserts) whether each Arrow sibling artifact was derived or passed through on [cp]:
 * "passed-through" if the ORIGINAL filename is still present, else "derived" if a content-hash-named
 * entry carries that sibling's marker class, else "absent".
 */
private fun recordMillArrowSiblingOutcomes(cp: List<String>): Map<String, String> {
    val jarPaths = cp.filter { it.endsWith(".jar") }.map { File(it) }
    return MILL_ARROW_SIBLING_MARKERS.mapValues { (artifactName, markerClass) ->
        when {
            cp.any { artifactName in it } -> "passed-through"
            jarPaths.any { f -> f.isFile && ZipFile(f).use { zip -> zip.getEntry(markerClass) != null } } -> "derived"
            else -> "absent"
        }
    }
}

/** Per-target findings from [assertMillArrowClasspath], carried into the committed evidence file. */
private class MillArrowScopeFindings(
    val derivedEntryPath: String,
    val derivedEntrySha256: String,
    val tastyCarrying: Boolean,
    val originalAbsent: Boolean,
    val toolLeakFree: Boolean,
    val kotlinStdlibMatch: Boolean,
    val destRooted: Boolean,
    val siblingOutcome: Map<String, String>,
)

/**
 * Classpath-content assertions for a single target ([targetName] = "compileClasspath" or "runClasspath"
 * -- log/evidence discrimination only), mirroring [MillPluginSubstitutionTest]'s own content-identification
 * shape (never by filename) plus [SbtPluginArrowValidationTest]'s Arrow-specific TASTY/sibling/kotlin-stdlib
 * checks: the substituted Arrow entry is identified by CONTENT (the unique entry whose zip contains
 * `arrow/core/Either.class`), that entry's `arrow/core/Either.class` must carry `TASTY`, the ORIGINAL
 * `arrow-core-jvm-2.2.3.jar` must be absent, the derived entry's path must be `.dest`-rooted, `kotlin-stdlib`
 * must be present and SHA-256-identical to the probe jar (and NOT `.dest`-rooted -- i.e. passed through,
 * never derived), and zero [TOOL_LEAK_DENYLIST]/`tasty-core` hits.
 */
private fun assertMillArrowClasspath(
    cp: List<String>,
    targetName: String,
    kotlinStdlibSha256: String,
    kettleConsumerNotSupport: Regex,
): MillArrowScopeFindings {
    val jarPaths = cp.filter { it.endsWith(".jar") }.map { File(it) }

    val arrowCoreCandidates = jarPaths.filter { f ->
        f.isFile && ZipFile(f).use { zip -> zip.getEntry("arrow/core/Either.class") != null }
    }
    withClue(
        "[$targetName] expected exactly one entry carrying arrow/core/Either.class, found " +
            "${arrowCoreCandidates.size}: ${arrowCoreCandidates.map { it.name }} -- full classpath: $cp",
    ) {
        arrowCoreCandidates shouldHaveSize 1
    }
    val derivedArrowCore = arrowCoreCandidates.single()

    val eitherClassBytes = ZipFile(derivedArrowCore).getBytes("arrow/core/Either.class")
        ?: error("no arrow/core/Either.class in $derivedArrowCore")
    val tastyCarrying = "TASTY" in eitherClassBytes.toString(StandardCharsets.ISO_8859_1)
    withClue(
        "[$targetName] the substituted Arrow entry's arrow/core/Either.class carries no TASTY attribute " +
            "-- scalac would silently fall back to Java interop. entry: $derivedArrowCore",
    ) {
        tastyCarrying.shouldBeTrue()
    }

    val originalAbsent = cp.none { it.endsWith("arrow-core-jvm-2.2.3.jar") }
    withClue("[$targetName] the ORIGINAL arrow-core-jvm-2.2.3.jar is still on the classpath: $cp") {
        originalAbsent.shouldBeTrue()
    }

    val destRooted = ".dest" in derivedArrowCore.path
    withClue(
        "[$targetName] the derived Arrow entry's path is not rooted under a .dest directory (PITFALLS #7): " +
            derivedArrowCore.path,
    ) {
        destRooted.shouldBeTrue()
    }

    val kotlinStdlibEntries = cp.filter { "kotlin-stdlib" in it && it.endsWith(".jar") }
    withClue("[$targetName] kotlin-stdlib missing from classpath: $cp") {
        kotlinStdlibEntries.shouldNotBeEmpty()
    }
    var kotlinStdlibMatch = true
    kotlinStdlibEntries.forEach { entry ->
        withClue(
            "[$targetName] kotlin-stdlib entry is under a .dest dir -- it was derived, not passed through: $entry",
        ) {
            entry shouldNotContain ".dest"
        }
        val sha = LocalMavenRepoFixture.sha256(Path.of(entry))
        if (sha != kotlinStdlibSha256) kotlinStdlibMatch = false
        withClue(
            "[$targetName] kotlin-stdlib entry $entry is not byte-identical to the probe jar -- " +
                "KotlinJarClassifier.isKotlinRuntimeJar did not pass it through unchanged",
        ) {
            sha shouldBe kotlinStdlibSha256
        }
    }

    var toolLeakFree = true
    for (denied in TOOL_LEAK_DENYLIST) {
        val hits = if (denied == "kettle-consumer") {
            cp.filter { kettleConsumerNotSupport.containsMatchIn(it) }
        } else {
            cp.filter { denied in it }
        }
        if (hits.isNotEmpty()) toolLeakFree = false
        withClue("[$targetName] TOOL_LEAK_DENYLIST entry '$denied' leaked onto the classpath: $hits") {
            hits shouldHaveSize 0
        }
    }
    val tastyCoreHits = cp.filter { "tasty-core" in it }
    if (tastyCoreHits.isNotEmpty()) toolLeakFree = false
    withClue("[$targetName] tasty-core leaked onto the classpath: $tastyCoreHits") { tastyCoreHits shouldHaveSize 0 }

    val siblingOutcome = recordMillArrowSiblingOutcomes(cp)

    return MillArrowScopeFindings(
        derivedEntryPath = derivedArrowCore.absolutePath,
        derivedEntrySha256 = LocalMavenRepoFixture.sha256(derivedArrowCore.toPath()),
        tastyCarrying = tastyCarrying,
        originalAbsent = originalAbsent,
        toolLeakFree = toolLeakFree,
        kotlinStdlibMatch = kotlinStdlibMatch,
        destRooted = destRooted,
        siblingOutcome = siblingOutcome,
    )
}
