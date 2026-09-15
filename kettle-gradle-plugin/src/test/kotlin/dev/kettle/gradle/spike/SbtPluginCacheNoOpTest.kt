package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import java.util.concurrent.TimeUnit

/**
 * Phase 27 / SBT-02, ROADMAP SC2 -- proves the PUBLISHED `kettle-sbt-plugin`'s `DerivedJarCache`-backed
 * caching is real, against a real `addSbtPlugin`'d consumer (not inline `build.sbt` text as Phase 26 did).
 * THREE sequential genuine sbt subprocess invocations against ONE project and ONE `KETTLE_CACHE_DIR`
 * root: run 1 (cold) derives (cache-miss log line + ConsumerMain's own `Kettle: derived ` banner), run 2
 * (warm, same everything) is a genuine no-op (cache-hit log line, NO re-derivation, a byte-identical
 * cached jar -- last-modified time AND SHA-256, never wall-clock speed alone), and run 3 (cache root
 * deleted -- the negative control) re-derives again under the SAME `(hash, kettleVersion, scalaVersion)`
 * cache-key filename, proving run 2's no-op was real caching and not a silently skipped task.
 */
class SbtPluginCacheNoOpTest {
    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `a second consecutive real sbt invocation reuses the cached derived jar and never re-derives`(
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

        // ONE isolation root reused by all three runs (sbt boot/coursier stay warm, the Kettle cache dir
        // under KETTLE_CACHE_DIR is the only variable under test) -- PITFALLS #11 per-run isolation, still
        // honoured: KETTLE_CACHE_DIR is pinned to ONE @TempDir path shared by all three invocations, on
        // purpose, since this test's whole point is run 2 (and run 3) following run 1 on the SAME cache.
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val cacheDir = temp.resolve("kettle-cache")
        val env = mapOf("KETTLE_CACHE_DIR" to cacheDir.toString())

        var verdictYes = true
        val failures = StringBuilder()

        fun fail(message: String) {
            verdictYes = false
            failures.appendLine(message)
        }

        val evidence = StringBuilder()
        evidence.appendLine(
            "sbt=${SbtPluginFixture.SBT_1X} scala=$scalaVersion kettle=$kettleVersion cacheDir=$cacheDir",
        )
        evidence.appendLine()

        // --- RUN 1 (cold) ---
        val run1 = ExternalLauncher
            .runSbt(
                projectDir,
                isolation,
                listOf("compile"),
                timeoutMinutes = 25,
                extraEnv = env,
            ).requireSuccess("sbt compile (run 1, cold Kettle cache)")

        evidence.appendLine("--- RUN 1 (cold) ---")
        run1.output
            .lines()
            .filter { it.contains("Kettle:") }
            .forEach { evidence.appendLine(it) }
        evidence.appendLine()

        if (!run1.output.contains("Kettle: deriving [") ||
            !Regex("""Kettle: deriving \[.*\(cache miss key=""").containsMatchIn(run1.output)
        ) {
            fail(
                "run 1 (cold) did not log a cache-miss derivation line ('Kettle: deriving [<scope>] <jar> " +
                    "(cache miss key=<sha256>)'):\n${run1.output}",
            )
        }
        if (!run1.output.contains("Kettle: derived ")) {
            fail(
                "run 1 (cold) is missing ConsumerMain's own banner 'Kettle: derived ' -- no evidence the " +
                    "forked subprocess actually ran:\n${run1.output}",
            )
        }
        if (run1.output.contains("Kettle: cache hit ")) {
            fail(
                "run 1 (cold cache) unexpectedly logged a cache hit -- the cache was not actually empty:\n${run1.output}",
            )
        }

        val cacheFileNameRegex = Regex("^[0-9a-f]{64}-.*\\.jar$")
        val entriesAfter1 = listCacheJars(cacheDir)
        if (entriesAfter1.size != 1) {
            fail("expected exactly one cache entry after run 1, found ${entriesAfter1.size}: $entriesAfter1")
        }
        val entry = entriesAfter1.singleOrNull()
        if (entry != null && !cacheFileNameRegex.matches(entry.fileName.toString())) {
            fail(
                "cache entry name '${entry.fileName}' does not match the (hash, kettleVersion, scalaVersion) " +
                    "shape ^[0-9a-f]{64}-.*\\.jar$",
            )
        }
        val entryName = entry?.fileName?.toString()
        val mtime1 = entry?.let { Files.getLastModifiedTime(it) }
        val sha1 = entry?.let { LocalMavenRepoFixture.sha256(it) }

        // --- RUN 2 (warm) ---
        val run2 = ExternalLauncher
            .runSbt(
                projectDir,
                isolation,
                listOf("compile"),
                timeoutMinutes = 25,
                extraEnv = env,
            ).requireSuccess("sbt compile (run 2, warm Kettle cache)")

        evidence.appendLine("--- RUN 2 (warm) ---")
        run2.output
            .lines()
            .filter { it.contains("Kettle:") }
            .forEach { evidence.appendLine(it) }
        evidence.appendLine()

        if (!run2.output.contains("Kettle: cache hit [")) {
            fail("run 2 (warm cache) did not log a cache hit -- caching did not actually occur:\n${run2.output}")
        }
        if (run2.output.contains("Kettle: deriving [")) {
            fail("run 2 (warm cache) unexpectedly RE-DERIVED -- not a real cache hit:\n${run2.output}")
        }
        if (run2.output.contains("Kettle: derived ")) {
            fail(
                "run 2 (warm cache) unexpectedly forked ConsumerMain again (its own banner is present) -- " +
                    "not a real no-op:\n${run2.output}",
            )
        }

        val mtime2 = entry?.let { Files.getLastModifiedTime(it) }
        val sha2 = entry?.let { LocalMavenRepoFixture.sha256(it) }
        if (mtime1 != null && mtime2 != null && mtime1 != mtime2) {
            fail(
                "cache entry last-modified time CHANGED between run 1 ($mtime1) and run 2 ($mtime2) -- not a true no-op",
            )
        }
        if (sha1 != null && sha2 != null && sha1 != sha2) {
            fail("cache entry SHA-256 CHANGED between run 1 ($sha1) and run 2 ($sha2) -- not a true no-op")
        }
        // Run 2 must also still `compile` successfully -- requireSuccess above already enforces this; the
        // cached jar is genuinely usable, not merely present on disk.

        // --- RUN 3 (cache deleted; the negative control) ---
        deleteRecursively(cacheDir)
        val run3 = ExternalLauncher
            .runSbt(
                projectDir,
                isolation,
                listOf("compile"),
                timeoutMinutes = 25,
                extraEnv = env,
            ).requireSuccess("sbt compile (run 3, cache deleted)")

        evidence.appendLine("--- RUN 3 (cache deleted) ---")
        run3.output
            .lines()
            .filter { it.contains("Kettle:") }
            .forEach { evidence.appendLine(it) }
        evidence.appendLine()

        if (!run3.output.contains("Kettle: deriving [")) {
            fail(
                "run 3 (cache deleted) did NOT re-derive -- run 2's no-op may have been a silently skipped " +
                    "task, not real caching:\n${run3.output}",
            )
        }
        if (!run3.output.contains("Kettle: derived ")) {
            fail("run 3 (cache deleted) is missing ConsumerMain's own banner 'Kettle: derived ':\n${run3.output}")
        }

        val entriesAfter3 = listCacheJars(cacheDir)
        if (entriesAfter3.size != 1) {
            fail("expected exactly one cache entry after run 3, found ${entriesAfter3.size}: $entriesAfter3")
        }
        val entry3 = entriesAfter3.singleOrNull()
        if (entry3 != null && entryName != null && entry3.fileName.toString() != entryName) {
            fail(
                "run 3's regenerated cache entry name '${entry3.fileName}' differs from run 1's '$entryName' -- " +
                    "the same (hash, kettleVersion, scalaVersion) key was expected to reappear",
            )
        }
        val mtime3 = entry3?.let { Files.getLastModifiedTime(it) }
        val sha3 = entry3?.let { LocalMavenRepoFixture.sha256(it) }

        // The recorded cache-entry filename ON ITS OWN LINE (never prefixed by other text) -- the
        // (hash, kettleVersion, scalaVersion) triple SC2's evidence must name literally.
        evidence.appendLine("cache-entry filename:")
        evidence.appendLine(entryName ?: "(no cache entry captured after run 1)")
        evidence.appendLine()
        evidence.appendLine("run 1: lastModified=$mtime1 sha256=$sha1")
        evidence.appendLine("run 2: lastModified=$mtime2 sha256=$sha2")
        evidence.appendLine("run 3: lastModified=$mtime3 sha256=$sha3")
        evidence.appendLine()

        val verdictLine = "SBT-02 second consecutive build is a no-op: " + if (verdictYes) "PASS" else "FAIL"
        evidence.appendLine(verdictLine)
        if (!verdictYes) {
            evidence.appendLine()
            evidence.appendLine("failure detail:")
            evidence.appendLine(failures.toString())
        }

        ExternalLauncher.recordDeliveryEvidence("27-03-sbt02-cache-noop.txt", evidence.toString())

        // Per plan discipline: if run 2 re-derives (or any other bar above is missed), do NOT relax the
        // assertion -- the evidence is already committed above; let this assertion FAIL.
        assertTrue(verdictYes, "SBT-02 cache no-op check failed -- see committed evidence for detail:\n$failures")
    }
}

private fun listCacheJars(cacheDir: Path): List<Path> {
    if (!Files.isDirectory(cacheDir)) return emptyList()
    return Files.list(cacheDir).use { it.toList() }.filter { it.fileName.toString().endsWith(".jar") }
}

private fun deleteRecursively(dir: Path) {
    if (!Files.exists(dir)) return
    Files.walk(dir).use { stream -> stream.sorted(Comparator.reverseOrder()).forEach { Files.delete(it) } }
}
