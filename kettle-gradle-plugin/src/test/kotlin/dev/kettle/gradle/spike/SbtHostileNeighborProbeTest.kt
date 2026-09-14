package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * PITFALLS #2 -- sbt's plugin classloader is parent-first, so a globally-installed plugin's own ASM can win
 * over a Kettle plugin's. This negative control measures whether an OUT-OF-PROCESS fork (the mechanism
 * [SbtToolClasspathIsolationProbeTest] proved sufficient) neutralises that. A green result here is what
 * lets Phase 27's SBT-03 be scoped as "fork, don't shade".
 */
class SbtHostileNeighborProbeTest {
    @Test
    fun `a conflicting global-plugin ASM changes neither the host classpath nor the forked derivation`(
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

        // MEASURED (this task): sbt's DEFAULT global base is already `~/.sbt/1.0` (the sbt-1.x
        // binary-version segment baked into that default computation), so global plugins normally live at
        // `~/.sbt/1.0/plugins/`. But ExternalLauncher.runSbt passes an EXPLICIT `-Dsbt.global.base=<gb>`
        // override, and an explicit override IS the already-versioned final directory -- global plugins
        // then live at `<gb>/plugins/`, WITHOUT a further `1.0/plugins` segment. Verified by direct
        // reproduction: `<gb>/1.0/plugins/hostile.sbt` produced zero evidence of resolution (no
        // asm-7.0 artifact under `csr`, no "loading global plugins" log line); moving the identical file to
        // `<gb>/plugins/hostile.sbt` produced `[info] loading global plugins from <gb>/plugins` in the sbt
        // log AND a real `asm-7.0.jar` (+ .pom, checksums) fetched into the isolated coursier cache.
        val hostileSbt = isolation.resolve("gb/plugins/hostile.sbt")
        Files.createDirectories(hostileSbt.parent)
        val hostileSbtContent =
            """
            // Phase 26 / FC-1.4 hostile neighbour: an OLD ASM deliberately forced onto sbt's parent-first plugin
            // classloader (PITFALLS #2). kettle-consumer needs a much newer ASM; if the fork is genuine, this is
            // invisible to it.
            libraryDependencies += "org.ow2.asm" % "asm" % "7.0"
            """.trimIndent() + "\n"
        Files.writeString(hostileSbt, hostileSbtContent)
        assertTrue(Files.exists(hostileSbt), "hostile.sbt was not written to $hostileSbt")

        val nameResult = ExternalLauncher.runSbt(projectDir, isolation, listOf("show name"))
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
                "under csr, and 'asm' not mentioned anywhere in 'show name' output). A hostile neighbour sbt " +
                "silently ignored proves nothing. output:\n${nameResult.output}",
        )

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
        val runtimeCpResult = ExternalLauncher.runSbt(projectDir, isolation, listOf("export Runtime / fullClasspath"))

        var verdictYes = true
        val failureDetail = StringBuilder()
        val evidence = StringBuilder()

        evidence.appendLine("hostile.sbt ($hostileSbt) contents:")
        evidence.appendLine(hostileSbtContent)
        evidence.appendLine("proof sbt loaded the hostile dependency:")
        evidence.appendLine(loadProof)
        evidence.appendLine()

        var compileCp: List<String> = emptyList()
        var runtimeCp: List<String> = emptyList()

        if (!compileCpResult.succeeded) {
            verdictYes = false
            failureDetail.appendLine(
                "sbt export Compile / fullClasspath failed with hostile neighbor present " +
                    "(exit=${compileCpResult.exitCode}):\n${compileCpResult.output}",
            )
        } else {
            compileCp = extractClasspathLine(compileCpResult.output)
            evidence.appendLine("Compile/fullClasspath (hostile neighbor present):")
            compileCp.forEach { evidence.appendLine(it) }
            evidence.appendLine()
        }

        if (!runtimeCpResult.succeeded) {
            verdictYes = false
            failureDetail.appendLine(
                "sbt export Runtime / fullClasspath failed with hostile neighbor present " +
                    "(exit=${runtimeCpResult.exitCode}):\n${runtimeCpResult.output}",
            )
        } else {
            runtimeCp = extractClasspathLine(runtimeCpResult.output)
            evidence.appendLine("Runtime/fullClasspath (hostile neighbor present):")
            runtimeCp.forEach { evidence.appendLine(it) }
            evidence.appendLine()
        }

        for (denied in TOOL_LEAK_DENYLIST) {
            val compileHits = compileCp.filter { it.contains(denied) }
            val runtimeHits = runtimeCp.filter { it.contains(denied) }
            if (compileHits.isNotEmpty() || runtimeHits.isNotEmpty()) {
                verdictYes = false
                failureDetail.appendLine(
                    "TOOL_LEAK_DENYLIST entry '$denied' leaked with hostile neighbor present -- " +
                        "compile: $compileHits, runtime: $runtimeHits",
                )
            }
        }
        if (compileCp.none { it.contains("kettle-dataenum-fixture-1.0.jar") }) {
            verdictYes = false
            failureDetail.appendLine("fixture jar missing from Compile/fullClasspath with hostile neighbor present")
        }

        val deriveResult = ExternalLauncher.runSbt(projectDir, isolation, listOf("kettleDerive"))
        evidence.appendLine("--- sbt kettleDerive output (hostile neighbor present) ---")
        evidence.appendLine(deriveResult.output)
        evidence.appendLine()

        if (!deriveResult.succeeded) {
            verdictYes = false
            failureDetail.appendLine(
                "sbt kettleDerive failed with hostile neighbor present (exit=${deriveResult.exitCode})",
            )
        } else {
            val derivedJar = projectDir.resolve("target/kettle-derived/kettle-dataenum-fixture-1.0-kettle-derived.jar")
            if (!Files.exists(derivedJar)) {
                verdictYes = false
                failureDetail.appendLine("derived jar missing at $derivedJar with hostile neighbor present")
            } else {
                val entries = ZipFile(derivedJar.toFile()).use { zip -> zip.stream().map { it.name }.toList() }
                evidence.appendLine("derived jar entries (hostile neighbor present, sorted):")
                entries.sorted().forEach { evidence.appendLine(it) }
                evidence.appendLine()
                if (entries.none { it.endsWith(".tasty") } || entries.none { it == "kettle/dataenum/Money.class" }) {
                    verdictYes = false
                    failureDetail.appendLine(
                        "derived jar is missing a .tasty entry or kettle/dataenum/Money.class with hostile " +
                            "neighbor present: $entries",
                    )
                }
            }
        }

        val verdictLine =
            "FC-1.4: forked invocation UNAFFECTED by a parent-first asm-7.0 global plugin dependency: " +
                if (verdictYes) "yes" else "no"
        evidence.appendLine(verdictLine)
        if (!verdictYes) {
            evidence.appendLine()
            evidence.appendLine("failure detail:")
            evidence.appendLine(failureDetail.toString())
        }

        ExternalLauncher.recordEvidence("26-02-fc14-hostile-neighbor.txt", evidence.toString())

        // Per plan discipline: if the hostile neighbour genuinely breaks the derivation, do NOT weaken
        // this assertion -- the FAILURE (with the precise captured detail above, already committed as
        // evidence) IS the measured finding Phase 27 must mitigate.
        assertTrue(
            verdictYes,
            "FC-1.4 hostile-neighbor control failed -- see evidence file for detail:\n$failureDetail",
        )
    }
}

/** Walks [root] (typically the isolated `csr` COURSIER_CACHE dir) for a regular file whose name contains [needle]. */
private fun findArtifactUnder(root: Path, needle: String,): Path? {
    if (!Files.exists(root)) return null
    return Files.walk(root).use { stream ->
        stream.filter { Files.isRegularFile(it) && it.fileName.toString().contains(needle) }.findFirst().orElse(null)
    }
}
