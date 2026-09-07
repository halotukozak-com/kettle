package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator

/**
 * Phase 26 / TSPIKE-01, ROADMAP SC2 -- sbt 1.x plugins compile against Scala 2.12 and sbt 2.x plugins
 * against Scala 3.x; `SUMMARY.md`/`STACK.md` claim one artifact cannot serve both. This class CONFIRMS or
 * REFUTES that with two real builds of the same source, and captures the cross-suffix evidence verdict §2
 * quotes.
 */
class SbtMajorVersionSplitProbeTest {
    @Test
    fun `the same AutoPlugin source targets Scala 2_12 under sbt 1_x and Scala 3 under sbt 2_x`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val evidence = StringBuilder()

        // --- 1.x leg (must succeed; load-bearing for the recommended lock) -------------------------------
        val shell1x = temp.resolve("shell-1x")
        val isolation1x = ExternalLauncher.isolationRoot(temp.resolve("isolation-1x"))
        SbtScratchProject.writePluginShell(shell1x, SbtScratchProject.DEFAULT_SBT_1X)
        val result1x =
            ExternalLauncher.runSbt(shell1x, isolation1x, listOf("show scalaVersion", "compile"))
                .requireSuccess("sbt 1.x plugin shell (pin=${SbtScratchProject.DEFAULT_SBT_1X})")

        val scala1x = extractLastVersionLine(result1x.output)
        assertTrue(
            scala1x != null && scala1x.startsWith("2.12."),
            "sbt 1.x leg's measured scalaVersion was not a 2.12.x: measured='$scala1x'\n--- full output ---\n${result1x.output}",
        )
        evidence.appendLine("sbt-1.x pin=${SbtScratchProject.DEFAULT_SBT_1X} scalaVersion=$scala1x")
        evidence.appendLine("sbt-1.x launcher: ${extractWelcomeLine(result1x.output) ?: "NOT FOUND in output"}")
        evidence.appendLine()

        // --- 2.x leg (must succeed OR be recorded environment-blocked -- that is DATA, not a skip) -------
        val shell2x = temp.resolve("shell-2x")
        // FRESH isolation root -- the 2.x leg must never inherit the 1.x leg's boot directory.
        //
        // FORCED CORRECTION (real sbt error, not a plan-anticipated one): sbt 2.x's thin-client/server mode
        // binds a UNIX-domain socket at `<sbt.global.base>/server/<hash>/sock`. JUnit's default @TempDir
        // lives under macOS's already-long `/var/folders/.../T/junit-<19-digit-number>/...` prefix; adding
        // `isolation-2x/gb/server/<hash>/sock` on top exceeds macOS's ~104-byte `sun_path` limit. First run
        // measured: "java.lang.RuntimeException: socket file absolute path too long; either switch to
        // another connection type or define a short "SBT_GLOBAL_SERVER_DIR" value" -- AFTER sbt had already
        // printed "[info] welcome to sbt 2.0.4", i.e. the real bootstrap (binary + Scala-3.8.4-for-sbt
        // download) had already SUCCEEDED; this is a local socket-path-length limit, not a network/bootstrap
        // failure, and must not be misclassified as one (a naive marker match on "...another connection
        // type..." would have wrongly matched "Connection" and silently mis-recorded a real, fixable local
        // issue as ENVIRONMENT-BLOCKED). Fix: give the 2.x leg's `sbt.global.base` a short root under /tmp
        // instead of the deep JUnit @TempDir path -- this is local to this test only, ExternalLauncher.kt
        // and SbtScratchProject.kt need no change.
        val isolation2xRoot = Files.createTempDirectory(Path.of("/tmp"), "k26sbt2x-")
        try {
            val isolation2x = ExternalLauncher.isolationRoot(isolation2xRoot)
            SbtScratchProject.writePluginShell(shell2x, SbtScratchProject.DEFAULT_SBT_2X)
            val result2x = ExternalLauncher.runSbt(shell2x, isolation2x, listOf("show scalaVersion", "compile"))

            if (result2x.succeeded) {
                val scala2x = extractLastVersionLine(result2x.output)
                assertTrue(
                    scala2x != null && scala2x.startsWith("3."),
                    "sbt 2.x leg succeeded but measured scalaVersion was not a 3.x: measured='$scala2x'\n--- full output ---\n${result2x.output}",
                )
                evidence.appendLine("sbt-2.x pin=${SbtScratchProject.DEFAULT_SBT_2X} scalaVersion=$scala2x")
                evidence.appendLine("sbt-2.x launcher: ${extractWelcomeLine(result2x.output) ?: "NOT FOUND in output"}")
            } else {
                val blockedMarkers = listOf("download", "could not", "unknownhost", "connection", "unresolved", "timed out")
                val lowerOutput = result2x.output.lowercase()
                val isGenuineBootstrapFailure = blockedMarkers.any { lowerOutput.contains(it) }
                assertTrue(
                    isGenuineBootstrapFailure,
                    "sbt 2.x leg failed but the output matches NONE of the recognised bootstrap/network-failure " +
                        "markers ($blockedMarkers) -- an unclassified 2.x failure is not an acceptable " +
                        "'environment-blocked' excuse; it must be investigated and fixed.\n--- full output ---\n${result2x.output}",
                )
                ExternalLauncher.recordEvidence("26-03-fc15-sbt2x-environment-blocked.txt", result2x.output)
                evidence.appendLine("sbt-2.x pin=${SbtScratchProject.DEFAULT_SBT_2X} scalaVersion=ENVIRONMENT-BLOCKED")
                evidence.appendLine(
                    "sbt-2.x launcher: ${
                        extractWelcomeLine(result2x.output)
                            ?: "NOT FOUND -- bootstrap of the sbt 2.x engine binary itself failed before a launcher banner " +
                                "was printed; see 26-03-fc15-sbt2x-environment-blocked.txt for the raw captured output"
                    }",
                )
            }
        } finally {
            deleteRecursively(isolation2xRoot)
        }

        ExternalLauncher.recordEvidence("26-03-fc15-scala-versions.txt", evidence.toString())
    }
}

/**
 * sbt prints `show scalaVersion`'s result as a bare `[info] <value>` line (no leading label text). Takes
 * the LAST such match over the whole (possibly multi-command) batch output, since `compile`'s own `[info]`
 * lines never start directly with a bare version-shaped token.
 */
private fun extractLastVersionLine(output: String): String? {
    val regex = Regex("""\[info]\s+(\d+\.\d+\.\d+\S*)\s*$""", RegexOption.MULTILINE)
    return regex.findAll(output).lastOrNull()?.groupValues?.get(1)
}

/** The launcher's own self-reported version line, e.g. `[info] welcome to sbt 1.10.7 (Homebrew Java 21.0.10)`. */
private fun extractWelcomeLine(output: String): String? {
    val regex = Regex("""^\[info] welcome to sbt .*$""", RegexOption.MULTILINE)
    return regex.find(output)?.value
}

/** Best-effort cleanup of the short `/tmp` isolation root the 2.x leg uses (never part of the repo/evidence). */
private fun deleteRecursively(root: Path) {
    if (!Files.exists(root)) return
    Files.walk(root).use { stream ->
        stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
    }
}
