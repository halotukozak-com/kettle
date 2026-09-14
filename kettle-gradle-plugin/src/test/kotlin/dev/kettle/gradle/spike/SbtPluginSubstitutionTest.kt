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
 * Phase 27 / SBT-01, ROADMAP SC1 -- the real-subprocess acceptance test for
 * [dev.kettle.sbt.KettleClasspathOverride]: a bare `addSbtPlugin` consumer with ZERO other Kettle lines
 * in its own `build.sbt` gets the derived, `.tasty`-carrying jar substituted onto BOTH `Compile` and
 * `Runtime` fullClasspath (confirmed by inspecting the actual resolved classpath contents, never merely
 * a successful compile), compiles a TASTY-only Scala 3 construct (impossible via Java interop, so a green
 * compile is direct evidence the derived jar was used), and runs on a real forked JVM (rung-3 evidence).
 */
class SbtPluginSubstitutionTest {
    @Test
    @Timeout(value = 25, unit = TimeUnit.MINUTES)
    fun `a bare addSbtPlugin consumer gets the derived jar on BOTH Compile and Runtime, compiles TASTY-only Scala 3, and runs on a real JVM`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val pluginRepo = SbtPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))

        val projectDir = Files.createDirectories(temp.resolve("project"))

        // The TASTY-only discriminator (measured in v1.2, KettleConsumerSampleProject.transformConsumerSource)
        // plus a `@main`-style entry point that prints a value only reachable by actually running
        // TransformConsumer.run -- rung-3 (real forked JVM) evidence, never .compile().success alone.
        val transformSource =
            """
            package kettle.consumer.transform

            import kettle.dataenum.Money

            object TransformConsumer:
              def run: Int =
                val bumped = Money(5, "USD").copy(amount = 8)
                bumped match
                  case Money(amount, _) => amount

            object TransformMain:
              def main(args: Array[String]): Unit = println("KETTLE-SBT-RUN=" + TransformConsumer.run)
            """.trimIndent()

        // EXACTLY this shape -- no `addSbtPlugin`/Kettle-plugin-configuration line anywhere in the
        // CONSUMER's own build.sbt. The bare fixture coordinate is the only permitted mention of the
        // literal substring "kettle" (it names the fixture artifact, not the plugin). `Compile / run /
        // fork := true` forces a genuinely separate JVM for `run`, so KETTLE-SBT-RUN=8 below is real JVM
        // execution, not an in-process sbt classloader trick. No `Compile / mainClass` setting is needed
        // -- TransformMain is the project's only main-method-bearing object, so sbt auto-selects it.
        val buildSbtBody =
            """
            ThisBuild / scalaVersion := "$scalaVersion"
            name := "sbt-plugin-substitution-probe"
            resolvers += "fixture-repo" at "${fixtureRepo.toUri()}"
            libraryDependencies += "com.example" % "kettle-dataenum-fixture" % "1.0"
            libraryDependencies += "org.jetbrains.kotlin" % "kotlin-stdlib" % "$kotlinVersion"
            Compile / run / fork := true
            """.trimIndent()

        SbtPluginFixture.writeConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            scalaVersion = scalaVersion,
            buildSbtBody = buildSbtBody,
            extraSourceFiles =
                mapOf(
                    "src/main/scala/kettle/consumer/transform/TransformConsumer.scala" to transformSource,
                ),
        )

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        // Four SEPARATE, SEQUENTIAL sbt invocations sharing ONE isolation root -- never two at once.
        val compileCpResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("export Compile / fullClasspath"),
                timeoutMinutes = 25,
                extraEnv = extraEnv,
            ).requireSuccess("sbt export Compile / fullClasspath")
        val runtimeCpResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("export Runtime / fullClasspath"),
                timeoutMinutes = 25,
                extraEnv = extraEnv,
            ).requireSuccess("sbt export Runtime / fullClasspath")
        val compileResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("compile"),
                timeoutMinutes = 25,
                extraEnv = extraEnv,
            ).requireSuccess("sbt compile")
        val runResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("run"),
                timeoutMinutes = 25,
                extraEnv = extraEnv,
            ).requireSuccess("sbt run")

        val compileCp = extractClasspathLine(compileCpResult.output)
        val runtimeCp = extractClasspathLine(runtimeCpResult.output)

        val kotlinStdlibProbeJar =
            Path.of(
                requireNotNull(System.getProperty("kettle.kotlinStdlibProbe.jar"))
                    .substringBefore(File.pathSeparatorChar),
            )
        val kotlinStdlibSha256 = LocalMavenRepoFixture.sha256(kotlinStdlibProbeJar)

        val compileDerivedJar = assertSubstitutedClasspath(compileCp, "Compile", kotlinStdlibSha256)
        assertSubstitutedClasspath(runtimeCp, "Runtime", kotlinStdlibSha256)

        val allOutputs =
            listOf(compileCpResult.output, runtimeCpResult.output, compileResult.output, runResult.output)
        assertTrue(
            allOutputs.any { it.contains("Kettle: derived ") },
            "ConsumerMain's own banner 'Kettle: derived ' never appeared across the four sbt invocations " +
                "-- compile output:\n${compileResult.output}\n\nrun output:\n${runResult.output}",
        )

        assertTrue(
            runResult.output.contains("KETTLE-SBT-RUN=8"),
            "expected 'KETTLE-SBT-RUN=8' in the forked run output -- rung-3 real-JVM execution. output:\n${runResult.output}",
        )

        val header = "sbt=${SbtPluginFixture.SBT_1X} scala=$scalaVersion kettle=$kettleVersion\n\n"

        ExternalLauncher.recordDeliveryEvidence(
            "27-02-sbt01-compile-fullclasspath.txt",
            header +
                "Compile/fullClasspath entries:\n" + compileCp.joinToString("\n") +
                "\n\nORIGINAL kettle-dataenum-fixture-1.0.jar present: no\n",
        )
        ExternalLauncher.recordDeliveryEvidence(
            "27-02-sbt01-runtime-fullclasspath.txt",
            header +
                "Runtime/fullClasspath entries:\n" + runtimeCp.joinToString("\n") +
                "\n\nORIGINAL kettle-dataenum-fixture-1.0.jar present: no\n",
        )

        val derivedJarEntries = ZipFile(compileDerivedJar).use { zip -> zip.stream().map { it.name }.toList() }
        val buildSbtText = Files.readString(projectDir.resolve("build.sbt"))
        val pluginsSbtText = Files.readString(projectDir.resolve("project/plugins.sbt"))

        val runOutputEvidence =
            buildString {
                appendLine("--- build.sbt ---")
                append(buildSbtText)
                appendLine("--- plugins.sbt ---")
                append(pluginsSbtText)
                appendLine()
                appendLine("--- derived jar zip entries (sorted) ---")
                derivedJarEntries.sorted().forEach { appendLine(it) }
                appendLine()
                appendLine("--- sbt export Compile / fullClasspath output ---")
                appendLine(compileCpResult.output)
                appendLine("--- sbt export Runtime / fullClasspath output ---")
                appendLine(runtimeCpResult.output)
                appendLine("--- sbt compile output ---")
                appendLine(compileResult.output)
                appendLine("--- sbt run output ---")
                appendLine(runResult.output)
                appendLine("SBT-01 both-scope substitution + rung-3 execution: PASS")
            }
        ExternalLauncher.recordDeliveryEvidence("27-02-sbt01-run-output.txt", runOutputEvidence)
    }
}

/**
 * SBT-01's classpath-content assertions for a single scope ([scopeName] = "Compile" or "Runtime" --
 * log/evidence discrimination only): the original plain fixture jar is GONE, exactly one entry is the
 * derived (TASTY-carrying) jar (identified by CONTENT, its filename is `<sha256>-<kettleVersion>-
 * <scalaVersion>.jar` by design), `kotlin-stdlib` passed through byte-identically, and zero
 * [TOOL_LEAK_DENYLIST] entries leaked. Returns the identified derived jar [File] for zip-entry evidence.
 */
private fun assertSubstitutedClasspath(
    cp: List<String>,
    scopeName: String,
    kotlinStdlibSha256: String,
): File {
    assertTrue(
        cp.none { it.endsWith("kettle-dataenum-fixture-1.0.jar") },
        "[$scopeName] the ORIGINAL plain fixture jar is still on the classpath: $cp",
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
        "[$scopeName] expected exactly one derived (TASTY-carrying) jar on the classpath, found " +
            "${derivedCandidates.size}: ${derivedCandidates.map { it.name }} -- full classpath: $cp",
    )
    val derivedJar = derivedCandidates.single()

    val kotlinStdlibEntries = cp.filter { it.contains("kotlin-stdlib") }
    assertTrue(kotlinStdlibEntries.isNotEmpty(), "[$scopeName] kotlin-stdlib missing from classpath: $cp")
    kotlinStdlibEntries.forEach { entry ->
        val sha = LocalMavenRepoFixture.sha256(Path.of(entry))
        assertEquals(
            kotlinStdlibSha256,
            sha,
            "[$scopeName] kotlin-stdlib entry $entry is not byte-identical to the probe jar -- " +
                "KotlinJarClassifier.isKotlinRuntimeJar did not pass it through unchanged",
        )
    }

    for (denied in TOOL_LEAK_DENYLIST) {
        val hits = cp.filter { it.contains(denied) }
        assertEquals(
            0,
            hits.size,
            "[$scopeName] TOOL_LEAK_DENYLIST entry '$denied' leaked onto the classpath: $hits",
        )
    }

    return derivedJar
}
