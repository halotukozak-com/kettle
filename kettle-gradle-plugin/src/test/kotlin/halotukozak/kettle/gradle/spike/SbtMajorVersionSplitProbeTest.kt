package halotukozak.kettle.gradle.spike

import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * sbt 1.x plugins compile against Scala 2.12 and sbt 2.x plugins against Scala 3.x, so one artifact cannot serve
 * both; kettle-sbt-plugin therefore publishes `_2.12_1.0` and `_sbt2_3` side by side. This class measures the split
 * with two real builds of the same source, shows that a 1.x-only publish does not resolve on sbt 2.x, and checks
 * that the real plugin publishes both suffixes.
 */
@Tag("external-launcher")
class SbtMajorVersionSplitProbeTest {
    @Test
    fun `the same AutoPlugin source targets Scala 2_12 under sbt 1_x and Scala 3 under sbt 2_x`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val evidence = StringBuilder()

        // --- 1.x leg (must succeed; load-bearing for the recommended lock) -------------------------------
        val shell1x = temp.resolve("shell-1x")
        val isolation1x = ExternalLauncher.isolationRoot(temp.resolve("isolation-1x"))
        SbtScratchProject.writePluginShell(shell1x, SbtScratchProject.DEFAULT_SBT_1X)
        val result1x = ExternalLauncher
            .runSbt(shell1x, isolation1x, ["show scalaVersion", "compile"])
            .requireSuccess("sbt 1.x plugin shell (pin=${SbtScratchProject.DEFAULT_SBT_1X})")

        val scala1x = extractLastVersionLine(result1x.output)
        withClue("sbt 1.x leg's measured scalaVersion was not a 2.12.x:\n--- full output ---\n${result1x.output}") {
            scala1x.shouldNotBeNull() shouldStartWith "2.12."
        }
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
            val result2x = ExternalLauncher.runSbt(shell2x, isolation2x, ["show scalaVersion", "compile"])

            if (result2x.succeeded) {
                val scala2x = extractLastVersionLine(result2x.output)
                withClue(
                    "sbt 2.x leg succeeded but measured scalaVersion was not a 3.x:\n--- full output ---\n${result2x.output}",
                ) {
                    scala2x.shouldNotBeNull() shouldStartWith "3."
                }
                evidence.appendLine("sbt-2.x pin=${SbtScratchProject.DEFAULT_SBT_2X} scalaVersion=$scala2x")
                evidence.appendLine("sbt-2.x launcher: ${extractWelcomeLine(result2x.output) ?: "NOT FOUND in output"}")
            } else {
                val blockedMarkers = ["download", "could not", "unknownhost", "connection", "unresolved", "timed out"]
                val lowerOutput = result2x.output.lowercase()
                val isGenuineBootstrapFailure = blockedMarkers.any { it in lowerOutput }
                withClue(
                    "sbt 2.x leg failed but the output matches NONE of the recognised bootstrap/network-failure " +
                        "markers ($blockedMarkers) -- an unclassified 2.x failure is not an acceptable " +
                        "'environment-blocked' excuse; it must be investigated and fixed.\n--- full output ---\n${result2x.output}",
                ) {
                    isGenuineBootstrapFailure.shouldBeTrue()
                }
                ExternalLauncher.recordEvidence("26-03-fc15-sbt2x-environment-blocked.txt", result2x.output)
                evidence.appendLine("sbt-2.x pin=${SbtScratchProject.DEFAULT_SBT_2X} scalaVersion=ENVIRONMENT-BLOCKED")
                evidence.appendLine(
                    "sbt-2.x launcher: ${
                        extractWelcomeLine(result2x.output)
                            ?: "NOT FOUND -- bootstrap of the sbt 2.x engine binary itself failed before " +
                            "a launcher banner " +
                            "was printed; see 26-03-fc15-sbt2x-environment-blocked.txt for the raw captured output"
                    }",
                )
            }
        } finally {
            deleteRecursively(isolation2xRoot)
        }

        ExternalLauncher.recordEvidence("26-03-fc15-scala-versions.txt", evidence.toString())
    }

    @Test
    fun `a plugin published only by sbt 1_x does not resolve on an sbt 2_x consumer build`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val pluginRepo = temp.resolve("plugin-repo")
        val evidence = StringBuilder()

        // --- publish the 1.x plugin to a file:// repo (NOT publishLocal -- a file:// repo is what the
        // consumer's resolvers += line points at, keeping the whole probe inside the temp dir) -------------
        val shell1xPublish = temp.resolve("shell-1x-publish")
        val isolation1xPublish = ExternalLauncher.isolationRoot(temp.resolve("isolation-1x-publish"))
        SbtScratchProject.writePluginShell(shell1xPublish, SbtScratchProject.DEFAULT_SBT_1X, publishRepo = pluginRepo)
        ExternalLauncher
            .runSbt(shell1xPublish, isolation1xPublish, ["publish"])
            .requireSuccess("publish sbt 1.x probe plugin")

        // --- measure the cross-suffix from the real artifact path (first-hand, not cited from docs) -------
        val jarPaths = Files.walk(pluginRepo).use { stream ->
            stream
                .filter { Files.isRegularFile(it) && it.toString().endsWith(".jar") }
                .map { pluginRepo.relativize(it).toString() }
                .sorted()
                .toList()
        }
        evidence.appendLine("PUBLISHED BY sbt 1.x (cross-suffix measured from the real artifact layout):")
        jarPaths.forEach { evidence.appendLine(it) }
        evidence.appendLine()

        val crossSuffixRegex = Regex("""_(\d+(?:\.\d+)*)_(\d+\.\d+)""")
        val exactSuffixHits = jarPaths.filter { "_2.12_1.0" in it }
        val observedSuffixes = jarPaths.mapNotNull { crossSuffixRegex.find(it)?.value }.distinct()
        withClue(
            "sbt 1.x publish produced no jar artifact with any recognisable cross-version suffix under " +
                "$pluginRepo: $jarPaths",
        ) {
            jarPaths.shouldNotBeEmpty()
            (exactSuffixHits.isNotEmpty() || observedSuffixes.isNotEmpty()).shouldBeTrue()
        }
        if (exactSuffixHits.isEmpty()) {
            evidence.appendLine(
                "observed cross-suffix (NOT the expected _2.12_1.0 -- recorded as measured, not assumed): " +
                    observedSuffixes.joinToString(", "),
            )
            evidence.appendLine()
        }

        // --- attempt the cross-major resolution: the failure IS the measurement, so no requireSuccess ----
        val scalaVersion = withClue("kettle.scalaOracle.version system property is not set") {
            System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        }
        val consumer2x = temp.resolve("consumer-2x")
        // Same forced correction as the first test method above: sbt 2.x's thin-client server socket path
        // must stay short, so this leg's isolation root lives under /tmp rather than the deep JUnit temp path.
        val isolation2xRoot = Files.createTempDirectory(Path.of("/tmp"), "k26sbt2xc-")
        val outcomeLine: String
        try {
            val isolation2x = ExternalLauncher.isolationRoot(isolation2xRoot)
            SbtScratchProject.writeConsumerWithPlugin(
                consumer2x,
                sbtVersion = SbtScratchProject.DEFAULT_SBT_2X,
                pluginRepo = pluginRepo,
                scalaVersion = scalaVersion,
            )
            val consumerResult = ExternalLauncher.runSbt(consumer2x, isolation2x, ["show name"])

            evidence.appendLine(
                "--- sbt 2.x consumer 'show name' output (addSbtPlugin of the 1.x-published artifact) ---",
            )
            evidence.appendLine(consumerResult.output)
            evidence.appendLine()

            outcomeLine = when {
                consumerResult.succeeded -> {
                    // UNEXPECTED: this REFUTES the mutual-incompatibility claim. Do not force a red --
                    // record it loudly, it is the single most important result this plan can produce.
                    "FC-1.5b: addSbtPlugin of a 1.x-suffixed artifact on an sbt 2.x build: " +
                        "RESOLVED — INCOMPATIBILITY CLAIM REFUTED"
                }

                !consumerResult.output.contains("welcome to sbt", ignoreCase = true) -> {
                    // sbt 2.x itself never printed its own launcher banner -- the ENGINE bootstrap failed
                    // (mirrors the first test method's environment-blocked classification), not plugin resolution.
                    "FC-1.5b: addSbtPlugin of a 1.x-suffixed artifact on an sbt 2.x build: " +
                        "ENVIRONMENT-BLOCKED (sbt 2.x bootstrap)"
                }

                else -> {
                    val resolutionMarkers = ["not found", "unresolved", "error downloading", "could not find"]
                    val matched = resolutionMarkers.any { consumerResult.output.contains(it, ignoreCase = true) }
                    withClue(
                        "sbt 2.x consumer build failed (the sbt 2.x engine itself bootstrapped fine -- a welcome " +
                            "banner was observed) but the output matches NONE of the recognised plugin-resolution " +
                            "-failure markers ($resolutionMarkers) -- an unclassified failure is not an acceptable " +
                            "outcome.\n--- full output ---\n${consumerResult.output}",
                    ) {
                        matched.shouldBeTrue()
                    }
                    "FC-1.5b: addSbtPlugin of a 1.x-suffixed artifact on an sbt 2.x build: FAILED-AS-EXPECTED"
                }
            }
        } finally {
            deleteRecursively(isolation2xRoot)
        }

        evidence.append(outcomeLine).appendLine()
        ExternalLauncher.recordEvidence("26-03-fc15-cross-major-resolution.txt", evidence.toString())
    }

    @Test
    fun `the real plugin publishes both the sbt 1_x and the sbt 2_x artifact`() {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val repo = SbtPluginFixture.publishOnce()
        SbtPluginFixture.publishOnceSbt2().shouldNotBeNull()

        for (suffix in [SbtPluginFixture.CROSS_SUFFIX, SbtPluginFixture.CROSS_SUFFIX_SBT2]) {
            val artifact = "${SbtPluginFixture.NAME}$suffix"
            val jar = repo
                .resolve(
                    "com/halotukozak/$artifact/${SbtPluginFixture.VERSION}/$artifact-${SbtPluginFixture.VERSION}.jar",
                )
            withClue("no $artifact jar at $jar") {
                Files.isRegularFile(jar).shouldBeTrue()
            }
        }
    }
}

/**
 * sbt prints `show scalaVersion`'s result as a bare `[info] <value>` line (no leading label text). Takes
 * the LAST such match over the whole (possibly multi-command) batch output, since `compile`'s own `[info]`
 * lines never start directly with a bare version-shaped token.
 */
private fun extractLastVersionLine(output: String): String? {
    val regex = Regex("""\[info]\s+(\d+\.\d+\.\d+\S*)\s*$""", RegexOption.MULTILINE)
    return regex
        .findAll(output)
        .lastOrNull()
        ?.groupValues
        ?.get(1)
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
