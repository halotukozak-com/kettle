package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
 * Phase 29 / SCALACLI-01, ROADMAP Phase 29 SC3 -- proves the DOCUMENTED scala-cli redirect is real: a real
 * `scala-cli export --sbt` of a real scala-cli project carrying a plain Kotlin jar dependency, retrofitted
 * with the real published `kettle-sbt-plugin`, compiles a TASTY-only Scala 3 construct and executes it on a
 * real forked JVM.
 */
class ScalaCliExportSbtTest {
    @Test
    @Timeout(value = 35, unit = TimeUnit.MINUTES)
    fun `scala-cli export --sbt, retrofitted with kettle-sbt-plugin, compiles a TASTY-only construct and runs on a real forked JVM`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SCALA_CLI_LAUNCHER_PROPERTY)
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val pluginRepo = SbtPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }
        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))

        // Step 3: the real scala-cli project -- Java-interop level ON PURPOSE (getAmount(), no copy/unapply):
        // scala-cli itself has no Kettle, so the pre-export source must be compilable by plain scalac.
        val scalaCliSrc = Files.createDirectories(temp.resolve("scalacli-src"))
        val baseSource =
            """
            //> using scala "$scalaVersion"
            //> using repository "${fixtureRepo.toUri()}"
            //> using dep "com.example:kettle-dataenum-fixture:1.0"
            //> using dep "org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion"

            import kettle.dataenum.Money

            @main def run(): Unit =
              val m = Money(5, "USD")
              println("KETTLE-SCALACLI-EXPORT-BASE=" + m.getAmount())
            """.trimIndent()
        Files.writeString(scalaCliSrc.resolve("Main.scala"), baseSource.trimEnd() + "\n")

        // Step 4: one real scala-cli invocation -- exportDir must NOT be pre-created, scala-cli creates it.
        val exportDir = temp.resolve("exported-sbt")
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val exportResult =
            ExternalLauncher.runScalaCli(
                projectDir = scalaCliSrc,
                isolation = isolation,
                // --power: scala-cli's own `export` sub-command is gated behind "power mode"; the isolated,
                // per-run SCALA_CLI_HOME set by runScalaCli does not inherit any global `power` config, so
                // the flag must be passed explicitly on every invocation (measured this session -- not
                // documented in 29-RESEARCH.md, whose manual run used a warmed, non-isolated SCALA_CLI_HOME).
                args = listOf("export", "--power", "--sbt", "-o", exportDir.toString(), scalaCliSrc.toString()),
                timeoutMinutes = 15,
            ).requireSuccess("scala-cli export --sbt")

        // Step 5: assert + record the measured export shape.
        assertTrue(Files.exists(exportDir.resolve("build.sbt")), "exported build.sbt missing")
        assertTrue(
            Files.exists(exportDir.resolve("project/build.properties")),
            "exported project/build.properties missing",
        )
        assertTrue(
            Files.exists(exportDir.resolve("src/main/scala/Main.scala")),
            "exported src/main/scala/Main.scala missing",
        )
        assertTrue(
            Files.notExists(exportDir.resolve("project/plugins.sbt")),
            "scala-cli export --sbt produced a project/plugins.sbt -- 29-RESEARCH measured it absent; the docs' " +
                "'create it from scratch' step must be revisited",
        )

        val exportedTree =
            Files.walk(exportDir).use { stream ->
                stream.filter { Files.isRegularFile(it) }
                    .map { exportDir.relativize(it).toString() }
                    .sorted()
                    .toList()
            }
        val exportedBuildSbtText = Files.readString(exportDir.resolve("build.sbt"))
        val exportedBuildProperties = Files.readString(exportDir.resolve("project/build.properties"))
        val exportedSbtVersion =
            exportedBuildProperties.lineSequence()
                .firstOrNull { it.startsWith("sbt.version=") }
                ?.substringAfter("sbt.version=")
                ?.trim()
                ?: error("no sbt.version= line in exported project/build.properties:\n$exportedBuildProperties")
        assertFalse(
            exportedSbtVersion.startsWith("1."),
            "scala-cli now exports sbt $exportedSbtVersion (sbt 1.x) -- the documented sbt-major-mismatch " +
                "pitfall in docs/USAGE.md no longer applies and must be updated",
        )

        // Step 6: rewrite the exported source to the TASTY-only construct (unreachable via Java interop --
        // a green compile is direct evidence the derived TASTY jar was used).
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
              def main(args: Array[String]): Unit = println("KETTLE-SCALACLI-RUN=" + TransformConsumer.run)
            """.trimIndent()
        Files.writeString(exportDir.resolve("src/main/scala/Main.scala"), transformSource.trimEnd() + "\n")

        // Step 7: patch the sbt major -- required before ANY sbt invocation, so the negative control and
        // the real run use the SAME sbt.
        Files.writeString(exportDir.resolve("project/build.properties"), "sbt.version=${SbtPluginFixture.SBT_1X}\n")

        val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        // Step 8: negative control -- one real sbt invocation, expected to FAIL. A green run here would
        // mean the whole test proves nothing.
        val negativeControl =
            ExternalLauncher.runSbt(
                exportDir,
                isolation,
                listOf("compile"),
                timeoutMinutes = 25,
                extraEnv = extraEnv,
            )
        assertFalse(
            negativeControl.succeeded,
            "the exported project compiled the TASTY-only construct WITHOUT the Kettle plugin -- the whole " +
                "test would be a no-op; full output: ${negativeControl.output}",
        )
        assertTrue(
            listOf("unapply", "copy").any { negativeControl.output.contains(it) },
            "expected 'unapply' or 'copy' in the negative control's failure output -- got:\n${negativeControl.output}",
        )

        // Step 9: apply the plugin -- the two documented edits. project/plugins.sbt is EXACTLY the two
        // lines SbtPluginFixture.writeConsumer itself produces; build.sbt is APPENDED to, never rewritten,
        // so the export's own scalaVersion/resolvers/libraryDependencies lines survive untouched.
        val pluginsSbtText =
            """resolvers += "kettle-plugin-repo" at "${pluginRepo.toUri()}"""" + "\n" +
                """addSbtPlugin("${SbtPluginFixture.ORG}" % "${SbtPluginFixture.NAME}" % "${SbtPluginFixture.VERSION}")""" +
                "\n"
        Files.writeString(exportDir.resolve("project/plugins.sbt"), pluginsSbtText)
        Files.writeString(
            exportDir.resolve("build.sbt"),
            Files.readString(exportDir.resolve("build.sbt")) + "\nCompile / run / fork := true\n",
        )
        val finalPluginsSbtText = Files.readString(exportDir.resolve("project/plugins.sbt"))
        val finalBuildSbtText = Files.readString(exportDir.resolve("build.sbt"))

        // Step 10: three real, SEQUENTIAL sbt invocations against exportDir, same isolation, same extraEnv.
        val compileResult =
            ExternalLauncher.runSbt(
                exportDir,
                isolation,
                listOf("compile"),
                timeoutMinutes = 25,
                extraEnv = extraEnv,
            ).requireSuccess("sbt compile (exported + retrofitted project)")
        val runtimeCpResult =
            ExternalLauncher.runSbt(
                exportDir,
                isolation,
                listOf("export Runtime / fullClasspath"),
                timeoutMinutes = 25,
                extraEnv = extraEnv,
            ).requireSuccess("sbt export Runtime / fullClasspath (exported + retrofitted project)")
        val runResult =
            ExternalLauncher.runSbt(
                exportDir,
                isolation,
                listOf("run"),
                timeoutMinutes = 25,
                extraEnv = extraEnv,
            ).requireSuccess("sbt run (exported + retrofitted project)")

        // Step 11: classpath assertions.
        val runtimeCp = extractClasspathLine(runtimeCpResult.output)
        assertTrue(
            runtimeCp.none { it.endsWith("kettle-dataenum-fixture-1.0.jar") },
            "the ORIGINAL plain fixture jar is still on the Runtime classpath: $runtimeCp",
        )
        val derivedCandidates =
            runtimeCp.filter { it.endsWith(".jar") }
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
            "expected exactly one derived (TASTY-carrying) jar on the Runtime classpath, found " +
                "${derivedCandidates.size}: ${derivedCandidates.map { it.name }} -- full classpath: $runtimeCp",
        )
        val derivedJar = derivedCandidates.single()

        val kotlinStdlibProbeJar =
            Path.of(
                requireNotNull(System.getProperty("kettle.kotlinStdlibProbe.jar"))
                    .substringBefore(File.pathSeparatorChar),
            )
        val kotlinStdlibSha256 = LocalMavenRepoFixture.sha256(kotlinStdlibProbeJar)
        val kotlinStdlibEntries = runtimeCp.filter { it.contains("kotlin-stdlib") }
        assertTrue(kotlinStdlibEntries.isNotEmpty(), "kotlin-stdlib missing from the Runtime classpath: $runtimeCp")
        kotlinStdlibEntries.forEach { entry ->
            assertEquals(
                kotlinStdlibSha256,
                LocalMavenRepoFixture.sha256(Path.of(entry)),
                "kotlin-stdlib entry $entry is not byte-identical to the probe jar -- " +
                    "KotlinJarClassifier.isKotlinRuntimeJar did not pass it through unchanged",
            )
        }
        for (denied in TOOL_LEAK_DENYLIST) {
            val hits = runtimeCp.filter { it.contains(denied) }
            assertEquals(0, hits.size, "TOOL_LEAK_DENYLIST entry '$denied' leaked onto the Runtime classpath: $hits")
        }

        // Step 12: run assertion.
        assertTrue(
            runResult.output.contains("KETTLE-SCALACLI-RUN=8"),
            "expected 'KETTLE-SCALACLI-RUN=8' in the forked run output -- full output:\n${runResult.output}",
        )
        val allOutputs = listOf(compileResult.output, runtimeCpResult.output, runResult.output)
        assertTrue(
            allOutputs.any { it.contains("Kettle: derived ") },
            "ConsumerMain's own banner 'Kettle: derived ' never appeared across the compile/classpath/run outputs",
        )

        // Step 13: three evidence files, each prefixed with the same header.
        val header =
            "scala-cli=${exportResult.command.first()} sbt=${SbtPluginFixture.SBT_1X} scala=$scalaVersion " +
                "kettle=$kettleVersion\n\n"

        ExternalLauncher.recordScalaCliEvidence(
            "29-01-export-sbt-tree.txt",
            header +
                "--- exported tree (sorted relative paths) ---\n" + exportedTree.joinToString("\n") +
                "\n\n--- exported build.sbt (verbatim) ---\n" + exportedBuildSbtText +
                "\n--- exported project/build.properties (verbatim, sbt.version=$exportedSbtVersion) ---\n" +
                exportedBuildProperties +
                "\nproject/plugins.sbt present after export: no\n" +
                "\n--- scala-cli export --sbt output ---\n" + exportResult.output,
        )

        ExternalLauncher.recordScalaCliEvidence(
            "29-01-export-sbt-negative-control.txt",
            header +
                "--- command ---\n" + negativeControl.command.joinToString(" ") +
                "\n--- exit code ---\n" + negativeControl.exitCode +
                "\n--- full output ---\n" + negativeControl.output +
                "\n\nSCALACLI-01 negative control (exported project without the Kettle plugin cannot compile " +
                "the TASTY-only construct): FAILED-AS-EXPECTED\n",
        )

        val derivedJarEntries = ZipFile(derivedJar).use { zip -> zip.stream().map { it.name }.toList() }
        val runOutputEvidence =
            buildString {
                append(header)
                appendLine("--- project/plugins.sbt (final) ---")
                append(finalPluginsSbtText)
                appendLine("--- build.sbt (final) ---")
                append(finalBuildSbtText)
                appendLine()
                appendLine("--- src/main/scala/Main.scala (rewritten) ---")
                appendLine(transformSource)
                appendLine()
                appendLine("--- derived jar zip entries (sorted) ---")
                derivedJarEntries.sorted().forEach { appendLine(it) }
                appendLine()
                appendLine("--- Runtime / fullClasspath entries ---")
                runtimeCp.forEach { appendLine(it) }
                appendLine()
                appendLine("--- sbt compile output ---")
                appendLine(compileResult.output)
                appendLine("--- sbt export Runtime / fullClasspath output ---")
                appendLine(runtimeCpResult.output)
                appendLine("--- sbt run output ---")
                appendLine(runResult.output)
                appendLine(
                    "SCALACLI-01 sbt redirect (real scala-cli export --sbt -> kettle-sbt-plugin applied -> " +
                        "real forked-JVM run): PASS",
                )
            }
        ExternalLauncher.recordScalaCliEvidence("29-01-export-sbt-run-output.txt", runOutputEvidence)
    }
}
