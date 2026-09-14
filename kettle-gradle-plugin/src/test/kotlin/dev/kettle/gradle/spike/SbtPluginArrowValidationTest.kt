package dev.kettle.gradle.spike

import dev.kettle.gradle.support.KettleConsumerSampleProject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Phase 27 / SBT-04, ROADMAP SC4 -- the sbt-delivery analogue of v1.2's CVALID-01/Phase 24 Gradle bar
 * ([dev.kettle.gradle.ArrowTransformAcceptanceTest]): a real, from-scratch sbt project with ONE
 * `addSbtPlugin(...)` line resolves the REAL published `io.arrow-kt` Arrow from Maven Central (zero
 * Kettle involvement in Arrow's own build), receives a Kettle-derived, TASTY-carrying jar on BOTH the
 * `Compile` and `Runtime` fullClasspath, compiles Arrow's `Either`/`Option`/`Ior` exhaustive matching,
 * declaration-site variance and `Either.swap()`, and EXECUTES on a real forked JVM printing the exact
 * v1.2 [KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT] string -- rung-3 evidence, never
 * `.compile()`-success alone.
 *
 * Kotlin-fidelity itself is NOT re-validated here (v1.0-v1.2 already did that) -- this test is scoped to
 * sbt-delivery correctness only, exactly mirroring the Gradle precedent's own KDoc narrowing (the
 * `X.right()`/`X.left()` package-facade surface is deliberately not re-exercised there either).
 */
class SbtPluginArrowValidationTest {
    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `real published Arrow consumed through only the new sbt plugin compiles and executes on a real JVM`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val pluginRepo = SbtPluginFixture.publishOnce()
        val glueRepo = temp.resolve("glue-repo").also { SbtPluginFixture.publishArrowGlue(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))

        val projectDir = Files.createDirectories(temp.resolve("project"))
        SbtPluginFixture.writeArrowConsumer(projectDir, pluginRepo, glueRepo, scalaVersion)

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        // Four SEPARATE, SEQUENTIAL sbt invocations sharing ONE isolation root -- never two at once.
        // If the primary io.arrow-kt:arrow-core-jvm:2.2.3 coordinate does not resolve, fall back to the
        // plain io.arrow-kt:arrow-core:2.2.3 coordinate (SBT-04's literal wording) and retry from scratch
        // -- either way, "real published, resolved from Central" is the whole point of the bar, never a
        // vendored local copy.
        var arrowCoordinateUsed = KettleConsumerSampleProject.ARROW_CORE_JVM_COORDINATE
        var exportCompileResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("export Compile / fullClasspath"),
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
            exportCompileResult =
                ExternalLauncher.runSbt(
                    projectDir,
                    isolation,
                    listOf("export Compile / fullClasspath"),
                    timeoutMinutes = 35,
                    extraEnv = extraEnv,
                ).requireSuccess("sbt export Compile / fullClasspath (fallback coordinate $arrowCoordinateUsed)")
        }

        val exportRuntimeResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("export Runtime / fullClasspath"),
                timeoutMinutes = 35,
                extraEnv = extraEnv,
            ).requireSuccess("sbt export Runtime / fullClasspath")
        val compileResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("compile"),
                timeoutMinutes = 35,
                extraEnv = extraEnv,
            ).requireSuccess("sbt compile")
        val runResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("run"),
                timeoutMinutes = 35,
                extraEnv = extraEnv,
            ).requireSuccess("sbt run")

        val compileCp = extractClasspathLine(exportCompileResult.output)
        val runtimeCp = extractClasspathLine(exportRuntimeResult.output)

        val kotlinStdlibProbeJar =
            Path.of(
                requireNotNull(System.getProperty("kettle.kotlinStdlibProbe.jar"))
                    .substringBefore(File.pathSeparatorChar),
            )
        val kotlinStdlibSha256 = LocalMavenRepoFixture.sha256(kotlinStdlibProbeJar)

        val compileFindings = assertArrowClasspath(compileCp, "Compile", kotlinStdlibSha256)
        val runtimeFindings = assertArrowClasspath(runtimeCp, "Runtime", kotlinStdlibSha256)

        assertTrue(
            runResult.output.contains("KETTLE-SBT-ARROW=" + KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT),
            "expected 'KETTLE-SBT-ARROW=${KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT}' in the " +
                "forked run output -- rung-3 real-JVM execution against the v1.2 Gradle precedent's exact " +
                "expected string. output:\n${runResult.output}",
        )

        // 27-RESEARCH's classpath-roots gap: a "Kettle: skipped " line for an Arrow class would mean
        // ConsumerMain's roots were missing an Arrow sibling or kotlin-stdlib (24-03's own measured
        // finding) -- record, never silently ignore, every such line across all four invocations.
        val allOutputs =
            listOf(
                exportCompileResult.output,
                exportRuntimeResult.output,
                compileResult.output,
                runResult.output,
            )
        val skipLines =
            allOutputs.flatMap { it.lines() }.filter { it.contains("Kettle: skipped ") }.distinct()

        val sbt04MainVerdict =
            compileFindings.tastyCarrying && runtimeFindings.tastyCarrying &&
                compileFindings.originalAbsent && runtimeFindings.originalAbsent &&
                compileFindings.toolLeakFree && runtimeFindings.toolLeakFree &&
                compileFindings.kotlinStdlibMatch && runtimeFindings.kotlinStdlibMatch
        val sbt04OutputVerdict =
            runResult.output.contains("KETTLE-SBT-ARROW=" + KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT)

        val header =
            "sbt=${SbtPluginFixture.SBT_1X} scala=$scalaVersion kettle=$kettleVersion " +
                "arrowCoordinate=$arrowCoordinateUsed\n\n"
        val buildSbtText = Files.readString(projectDir.resolve("build.sbt"))
        val pluginsSbtText = Files.readString(projectDir.resolve("project/plugins.sbt"))

        val evidence =
            buildString {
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
                        "${if (compileFindings.kotlinStdlibMatch && runtimeFindings.kotlinStdlibMatch) "yes" else "no"}",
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
                    "SBT-04 executed output matches the v1.2 Gradle precedent byte-for-byte: " +
                        if (sbt04OutputVerdict) "PASS" else "FAIL",
                )
            }
        ExternalLauncher.recordDeliveryEvidence("27-04-sbt04-arrow.txt", evidence)

        assertTrue(sbt04MainVerdict, "SBT-04 classpath-content bar failed -- see committed evidence for detail")
        assertTrue(sbt04OutputVerdict, "SBT-04 executed-output bar failed -- see committed evidence for detail")
    }
}

/** kettle-consumer's own tool jars; a class-content marker unique to each Arrow sibling artifact --
 *  needed because, unlike Gradle's `<originalName>-kettle-derived.jar` naming, a DERIVED sbt classpath
 *  entry's filename is content-hash-based (`<sha256>-<kettleVersion>-<scalaVersion>.jar`) and carries no
 *  trace of the original artifact name, so sibling identification must be by CONTENT (a class only that
 *  artifact carries), never by filename, on the derived side. Open Question 4 (24-RESEARCH.md): either
 *  outcome (derived or passed-through) is acceptable -- RECORDED, never asserted. */
private val ARROW_SIBLING_MARKERS =
    linkedMapOf(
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
    return ARROW_SIBLING_MARKERS.mapValues { (artifactName, markerClass) ->
        when {
            cp.any { it.contains(artifactName) } -> "passed-through"
            jarPaths.any { f -> f.isFile && ZipFile(f).use { zip -> zip.getEntry(markerClass) != null } } -> "derived"
            else -> "absent"
        }
    }
}

/** Per-scope findings from [assertArrowClasspath], carried into the committed evidence file. */
private data class ArrowScopeFindings(
    val derivedEntryPath: String,
    val derivedEntrySha256: String,
    val tastyCarrying: Boolean,
    val originalAbsent: Boolean,
    val toolLeakFree: Boolean,
    val kotlinStdlibMatch: Boolean,
    val siblingOutcome: Map<String, String>,
)

/**
 * SBT-04's classpath-content assertions for a single scope ([scopeName] = "Compile" or "Runtime" -- log/
 * evidence discrimination only). The substituted Arrow entry is identified by CONTENT (the cache filename
 * carries no artifact name): the unique entry whose zip contains `arrow/core/Either.class`.
 */
private fun assertArrowClasspath(
    cp: List<String>,
    scopeName: String,
    kotlinStdlibSha256: String,
): ArrowScopeFindings {
    val jarPaths = cp.filter { it.endsWith(".jar") }.map { File(it) }

    val arrowCoreCandidates =
        jarPaths.filter { f ->
            f.isFile &&
                ZipFile(f).use { zip -> zip.getEntry("arrow/core/Either.class") != null }
        }
    assertEquals(
        1,
        arrowCoreCandidates.size,
        "[$scopeName] expected exactly one entry carrying arrow/core/Either.class, found " +
            "${arrowCoreCandidates.size}: ${arrowCoreCandidates.map { it.name }} -- full classpath: $cp",
    )
    val derivedArrowCore = arrowCoreCandidates.single()

    val eitherClassBytes =
        ZipFile(derivedArrowCore).use { zip ->
            val entry =
                zip.getEntry("arrow/core/Either.class") ?: error("no arrow/core/Either.class in $derivedArrowCore")
            zip.getInputStream(entry).use { it.readBytes() }
        }
    val tastyCarrying = String(eitherClassBytes, StandardCharsets.ISO_8859_1).contains("TASTY")
    assertTrue(
        tastyCarrying,
        "[$scopeName] the substituted Arrow entry's arrow/core/Either.class carries no TASTY attribute " +
            "-- scalac would silently fall back to Java interop. entry: $derivedArrowCore",
    )

    val originalAbsent = cp.none { it.endsWith("arrow-core-jvm-2.2.3.jar") }
    assertTrue(originalAbsent, "[$scopeName] the ORIGINAL arrow-core-jvm-2.2.3.jar is still on the classpath: $cp")

    val kotlinStdlibEntries = cp.filter { it.contains("kotlin-stdlib") }
    assertTrue(kotlinStdlibEntries.isNotEmpty(), "[$scopeName] kotlin-stdlib missing from classpath: $cp")
    var kotlinStdlibMatch = true
    kotlinStdlibEntries.forEach { entry ->
        val sha = LocalMavenRepoFixture.sha256(Path.of(entry))
        if (sha != kotlinStdlibSha256) kotlinStdlibMatch = false
        assertEquals(
            kotlinStdlibSha256,
            sha,
            "[$scopeName] kotlin-stdlib entry $entry is not byte-identical to the probe jar -- " +
                "KotlinJarClassifier.isKotlinRuntimeJar did not pass it through unchanged",
        )
    }

    var toolLeakFree = true
    for (denied in TOOL_LEAK_DENYLIST) {
        val hits = cp.filter { it.contains(denied) }
        if (hits.isNotEmpty()) toolLeakFree = false
        assertEquals(0, hits.size, "[$scopeName] TOOL_LEAK_DENYLIST entry '$denied' leaked onto the classpath: $hits")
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
