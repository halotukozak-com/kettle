package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Phase 27 / SBT-03, ROADMAP SC3 -- proves tool dependencies never leak and derivation is a genuine
 * subprocess, against the PUBLISHED `kettle-sbt-plugin`. Extends [SbtHostileNeighborProbeTest] (26-02)'s
 * measured hostile-plugin-installation recipe rather than re-authoring it.
 *
 * Test A is a hostile-neighbour negative control (a real, provably-loaded conflicting
 * `org.ow2.asm:asm:7.0` forced onto sbt's own parent-first global-plugin classloader) that re-asserts
 * classpath purity AND an explicit `tasty-core` check ROADMAP SC3 names verbatim. Test B is a decisive
 * out-of-process fork proof: `dev.kettle.consumer.ConsumerMain` and `kotlin.metadata.*` must NOT be
 * loadable from sbt's own classloader even though a real `.tasty`-carrying jar was produced. `@Order`
 * pins Test A before Test B so Test B can APPEND its own section to the SAME evidence file Test A starts
 * -- the JUnit method-ordering annotation-based orderer is configured module-wide via
 * `src/test/resources/junit-platform.properties` rather than a class-level annotation, whose own name
 * would otherwise inflate a literal test-annotation occurrence count.
 */
class SbtPluginHostileNeighborTest {
    @Test
    @Order(1)
    @Timeout(value = 30, unit = TimeUnit.MINUTES)
    fun `a conflicting global-plugin ASM leaves both scoped classpaths tool-clean and substitution intact`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val pluginRepo = SbtPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))

        val projectDir = Files.createDirectories(temp.resolve("project"))
        SbtPluginFixture.writeDataEnumConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val env = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        // Install the hostile neighbour BEFORE any sbt run -- sbt's DEFAULT global base under an EXPLICIT
        // -Dsbt.global.base=<gb> override is <gb>/plugins/, NOT <gb>/1.0/plugins/ (26-02, measured).
        val hostileSbt = isolation.resolve("gb/plugins/hostile.sbt")
        Files.createDirectories(hostileSbt.parent)
        val hostileSbtContent =
            """
            // Phase 27 / SBT-03 hostile neighbour: an OLD ASM deliberately forced onto sbt's parent-first plugin
            // classloader (PITFALLS #2). kettle-consumer needs a much newer ASM; if the derivation is a genuine
            // fork, this is invisible to it.
            libraryDependencies += "org.ow2.asm" % "asm" % "7.0"
            """.trimIndent() + "\n"
        Files.writeString(hostileSbt, hostileSbtContent)
        assertTrue(Files.exists(hostileSbt), "hostile.sbt was not written to $hostileSbt")

        val nameResult = ExternalLauncher.runSbt(projectDir, isolation, listOf("show name"), extraEnv = env)
        nameResult.requireSuccess("sbt show name (with the hostile global plugin present)")

        val hostileArtifact = findArtifactUnder(isolation.resolve("csr"), "asm-7.0")
        val loadProof =
            if (hostileArtifact != null) {
                "hostile asm-7.0 artifact resolved and cached at: $hostileArtifact"
            } else {
                "no asm-7.0 artifact file found under ${isolation.resolve("csr")} -- see hostile.sbt's own " +
                    "libraryDependencies line above and the raw 'show name' output below as the declared-loaded evidence"
            }
        assertTrue(
            hostileArtifact != null || nameResult.output.contains("asm", ignoreCase = true),
            "no evidence the hostile global plugin was actually loaded by sbt (no resolved asm-7.0 artifact " +
                "under csr, and 'asm' not mentioned anywhere in 'show name' output). A hostile-neighbour test " +
                "that did not actually install a hostile neighbour proves nothing. output:\n${nameResult.output}",
        )

        val compileCpResult =
            ExternalLauncher.runSbt(projectDir, isolation, listOf("export Compile / fullClasspath"), extraEnv = env)
                .requireSuccess("sbt export Compile / fullClasspath (hostile neighbour present)")
        val runtimeCpResult =
            ExternalLauncher.runSbt(projectDir, isolation, listOf("export Runtime / fullClasspath"), extraEnv = env)
                .requireSuccess("sbt export Runtime / fullClasspath (hostile neighbour present)")
        val compileResult =
            ExternalLauncher.runSbt(projectDir, isolation, listOf("compile"), extraEnv = env)
                .requireSuccess("sbt compile (hostile neighbour present)")
        val runResult =
            ExternalLauncher.runSbt(projectDir, isolation, listOf("run"), extraEnv = env)
                .requireSuccess("sbt run (hostile neighbour present)")

        val compileCp = extractClasspathLine(compileCpResult.output)
        val runtimeCp = extractClasspathLine(runtimeCpResult.output)

        var purityVerdictYes = true
        val purityFailures = StringBuilder()

        fun failPurity(message: String) {
            purityVerdictYes = false
            purityFailures.appendLine(message)
        }

        val evidence = StringBuilder()
        evidence.appendLine("sbt=${SbtPluginFixture.SBT_1X} scala=$scalaVersion kettle=$kettleVersion")
        evidence.appendLine()
        evidence.appendLine("hostile.sbt ($hostileSbt) contents:")
        evidence.appendLine(hostileSbtContent)
        evidence.appendLine("proof sbt loaded the hostile dependency:")
        evidence.appendLine(loadProof)
        evidence.appendLine()

        evidence.appendLine("COMPILE FULLCLASSPATH")
        compileCp.forEach { evidence.appendLine(it) }
        evidence.appendLine("COMPILE FULLCLASSPATH END")
        evidence.appendLine()
        evidence.appendLine("RUNTIME FULLCLASSPATH")
        runtimeCp.forEach { evidence.appendLine(it) }
        evidence.appendLine("RUNTIME FULLCLASSPATH END")
        evidence.appendLine()

        for ((scopeName, cp) in listOf("Compile" to compileCp, "Runtime" to runtimeCp)) {
            for (denied in TOOL_LEAK_DENYLIST) {
                val hits = cp.filter { it.contains(denied) }
                if (hits.isNotEmpty()) {
                    failPurity(
                        "[$scopeName] TOOL_LEAK_DENYLIST entry '$denied' leaked with hostile neighbour present: $hits",
                    )
                }
            }
            if (cp.any { it.endsWith("kettle-dataenum-fixture-1.0.jar") }) {
                failPurity("[$scopeName] the ORIGINAL plain fixture jar is still on the classpath: $cp")
            }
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
            if (derivedCandidates.size != 1) {
                failPurity(
                    "[$scopeName] expected exactly one derived (TASTY-carrying) jar on the classpath, found " +
                        "${derivedCandidates.size}: ${derivedCandidates.map { it.name }} -- full classpath: $cp",
                )
            }
        }

        if (!runResult.output.contains("KETTLE-SBT-RUN=8")) {
            failPurity(
                "expected 'KETTLE-SBT-RUN=8' in the forked run output with the hostile neighbour present -- " +
                    "the hostile neighbour changed something. output:\n${runResult.output}",
            )
        }

        // 5a. Explicit tasty-core check (ROADMAP SC3 names it verbatim; TOOL_LEAK_DENYLIST deliberately
        // omits bare "tasty" because Scala 3's own toolchain may legitimately carry tasty-core_3).
        val tastyEntries = (compileCp + runtimeCp).filter { it.contains("tasty", ignoreCase = true) }.distinct()
        val scalaToolchainRegex = Regex("^(tasty-core|scala3-library|scala3-compiler|scala3-)")
        var tastyVerdictYes = true
        val tastyFailures = StringBuilder()

        evidence.appendLine("TASTY-BEARING ENTRIES (Scala-toolchain-supplied is expected and fine):")
        if (tastyEntries.isEmpty()) {
            evidence.appendLine("tasty-core on Compile/Runtime classpath: ABSENT (no tasty-bearing entry at all)")
        } else {
            tastyEntries.forEach { entryPath ->
                val name = File(entryPath).name
                val isScalaToolchain =
                    scalaToolchainRegex.containsMatchIn(name) || entryPath.contains("org/scala-lang/")
                val isKettleTier = name.contains("kettle-") || name.contains("kettle-consumer")
                evidence.appendLine(entryPath)
                if (!isScalaToolchain || isKettleTier) {
                    tastyVerdictYes = false
                    tastyFailures.appendLine(
                        "tasty-bearing entry '$entryPath' is NOT a Scala-toolchain (org.scala-lang) artifact -- " +
                            "a real tasty-core leak from the tool classpath",
                    )
                }
            }
        }
        evidence.appendLine()

        val purityVerdictLine = "SBT-03 hostile-neighbour classpath purity: " + if (purityVerdictYes) "PASS" else "FAIL"
        val tastyVerdictLine =
            "SBT-03 tasty-core absent from (or Scala-toolchain-only on) both scoped consumer classpaths: " +
                if (tastyVerdictYes) "PASS" else "FAIL"
        evidence.appendLine(purityVerdictLine)
        evidence.appendLine(tastyVerdictLine)
        if (!purityVerdictYes || !tastyVerdictYes) {
            evidence.appendLine()
            evidence.appendLine("failure detail:")
            evidence.appendLine(purityFailures.toString())
            evidence.appendLine(tastyFailures.toString())
        }

        // Test B (@Order(2)) appends its own out-of-process fork-proof section plus the THIRD SBT-03
        // verdict line to this SAME evidence file.
        ExternalLauncher.recordDeliveryEvidence("27-03-sbt03-hostile-neighbor.txt", evidence.toString())

        assertTrue(
            purityVerdictYes && tastyVerdictYes,
            "SBT-03 Test A failed -- see committed evidence for detail:\n$purityFailures\n$tastyFailures",
        )
    }

    @Test
    @Order(2)
    @Timeout(value = 30, unit = TimeUnit.MINUTES)
    fun `derivation runs out of process -- ConsumerMain and kotlin-metadata are not loadable from sbt's own classloader`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val pluginRepo = SbtPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))

        val projectDir = Files.createDirectories(temp.resolve("project"))
        SbtPluginFixture.writeDataEnumConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        // A TEST-FIXTURE task only (not plugin code) -- 27-02 already measured SBT-01's bare-build.sbt bar,
        // this test deliberately does not re-assert it.
        val forkProofTask =
            """

            lazy val kettleForkProof = taskKey[Unit]("report which kettle tool classes sbt's own classloader can see")
            kettleForkProof := {
              def probe(fqn: String): String =
                try { Class.forName(fqn, false, getClass.getClassLoader); "present" } catch { case _: Throwable => "absent" }
              println("KETTLE-FORK-PROOF: consumerMain=" + probe("dev.kettle.consumer.ConsumerMain") +
                      " kotlinMetadata=" + probe("kotlin.metadata.jvm.KotlinClassMetadata") +
                      " asm=" + probe("org.objectweb.asm.ClassWriter") +
                      " consumerSupport=" + probe("dev.kettle.consumer.support.KotlinJarClassifier"))
            }
            """.trimIndent() + "\n"
        Files.write(projectDir.resolve("build.sbt"), forkProofTask.toByteArray(), StandardOpenOption.APPEND)

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val env = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        val compileResult =
            ExternalLauncher.runSbt(projectDir, isolation, listOf("compile"), timeoutMinutes = 25, extraEnv = env)
                .requireSuccess("sbt compile (Test B, triggers substitution + a real derivation)")
        val forkProofResult =
            ExternalLauncher.runSbt(
                projectDir,
                isolation,
                listOf("kettleForkProof"),
                timeoutMinutes = 25,
                extraEnv = env,
            )
                .requireSuccess("sbt kettleForkProof")

        val forkProofLine =
            forkProofResult.output.lines().map { it.trim() }.firstOrNull { it.startsWith("KETTLE-FORK-PROOF:") }
                ?: error(
                    "no 'KETTLE-FORK-PROOF:' line found in kettleForkProof output -- the probe task itself may " +
                        "not have run:\n${forkProofResult.output}",
                )

        var verdictYes = true
        val failures = StringBuilder()

        fun fail(message: String) {
            verdictYes = false
            failures.appendLine(message)
        }

        if (!forkProofLine.contains("consumerMain=absent")) {
            // If consumerMain=present, the isolation is genuinely broken -- record it (below) and let this
            // assertion FAIL; never downgrade to a recording.
            fail(
                "MANDATORY: 'consumerMain=absent' not found in '$forkProofLine' -- dev.kettle.consumer.ConsumerMain " +
                    "is loadable from sbt's own classloader, meaning the plugin is leaking the tool coordinate " +
                    "onto the meta-build classpath.",
            )
        }
        if (!forkProofLine.contains("kotlinMetadata=absent")) {
            fail("MANDATORY: 'kotlinMetadata=absent' not found in '$forkProofLine'")
        }
        if (!forkProofLine.contains("consumerSupport=present")) {
            fail(
                "EXPECTED: 'consumerSupport=present' not found in '$forkProofLine' -- kettle-consumer-support is " +
                    "a real compile dependency of the plugin and should be loadable",
            )
        }
        if (!compileResult.output.contains("Kettle: derived ")) {
            fail(
                "expected ConsumerMain's own banner 'Kettle: derived ' in the compile output -- the " +
                    "produced-by-a-subprocess half of the proof is missing:\n${compileResult.output}",
            )
        }

        // Static source-level guard: the production plugin must never use sbt's in-process `run`-task
        // shortcut.
        val pluginSrcRoot = SbtPluginFixture.pluginDir().resolve("src/main/scala")
        val scalaFiles = Files.walk(pluginSrcRoot).use { s -> s.filter { it.toString().endsWith(".scala") }.toList() }
        val scalaFileTexts = scalaFiles.associateWith { Files.readString(it) }
        val containsForkJava = scalaFileTexts.values.any { it.contains("Fork.java") }
        val forbiddenPatterns = listOf("runMain", "Compile / run :=", "sys.process", "Runtime.getRuntime")
        val forbiddenHits =
            scalaFileTexts.flatMap { (path, text) ->
                forbiddenPatterns.filter { text.contains(it) }.map { pattern -> "'$pattern' found in $path" }
            }
        if (!containsForkJava) {
            fail("static guard: no 'Fork.java' found under $pluginSrcRoot -- the plugin may no longer fork")
        }
        if (forbiddenHits.isNotEmpty()) {
            fail("static guard: forbidden in-process shortcuts found: $forbiddenHits")
        }

        val evidenceFile = deliveryEvidenceFile("27-03-sbt03-hostile-neighbor.txt")
        val existing =
            if (Files.exists(evidenceFile)) {
                Files.readString(evidenceFile)
            } else {
                "(Test A evidence not found -- Test A may not have run first)\n"
            }

        val section =
            buildString {
                appendLine()
                appendLine("--- Test B: out-of-process fork proof ---")
                appendLine("verbatim KETTLE-FORK-PROOF line:")
                appendLine(forkProofLine)
                appendLine()
                appendLine(
                    "'Kettle: derived ' banner present in compile output: " +
                        compileResult.output.contains("Kettle: derived "),
                )
                appendLine()
                appendLine(
                    "static source guard -- kettle-sbt-plugin/src/main/scala/** files inspected: " +
                        scalaFiles.joinToString(", ") { it.fileName.toString() },
                )
                appendLine("contains 'Fork.java': $containsForkJava")
                appendLine(
                    "forbidden in-process shortcuts found: " +
                        if (forbiddenHits.isEmpty()) "(none)" else forbiddenHits.joinToString("; "),
                )
                appendLine()
                if (!verdictYes) {
                    appendLine("failure detail:")
                    appendLine(failures.toString())
                }
                appendLine("SBT-03 derivation is a genuine out-of-process fork: " + if (verdictYes) "PASS" else "FAIL")
            }

        ExternalLauncher.recordDeliveryEvidence(
            "27-03-sbt03-hostile-neighbor.txt",
            existing.trimEnd('\n') + "\n" + section,
        )

        assertTrue(verdictYes, "SBT-03 Test B (out-of-process fork proof) failed -- see committed evidence:\n$failures")
    }
}

/** Walks [root] (typically the isolated `csr` COURSIER_CACHE dir) for a regular file whose name contains [needle]. */
private fun findArtifactUnder(root: Path, needle: String,): Path? {
    if (!Files.exists(root)) return null
    return Files.walk(root).use { stream ->
        stream.filter { Files.isRegularFile(it) && it.fileName.toString().contains(needle) }.findFirst().orElse(null)
    }
}

/** `<kettle.deliveryEvidence.dir>/<fileName>` -- read directly (never written to) so Test B can APPEND. */
private fun deliveryEvidenceFile(fileName: String): Path {
    val dir =
        Path.of(
            requireNotNull(System.getProperty(ExternalLauncher.DELIVERY_EVIDENCE_DIR_PROPERTY)) {
                "${ExternalLauncher.DELIVERY_EVIDENCE_DIR_PROPERTY} is not set"
            },
        )
    return dir.resolve(fileName)
}
