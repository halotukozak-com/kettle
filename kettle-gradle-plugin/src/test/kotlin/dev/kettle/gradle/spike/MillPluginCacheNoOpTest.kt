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
 * Phase 28 / MILL-02, ROADMAP SC2 -- proves the PUBLISHED `kettle-mill-plugin`'s `DerivedJarCache`-backed
 * caching is real, against a real, from-scratch `KettleModule` consumer. THREE sequential, genuine
 * `mill --no-daemon` subprocess invocations against ONE project and ONE `KETTLE_CACHE_DIR` root: run 1
 * (cold) derives (cache-miss log line + the landed `Task.dest`-rooted `PathRef`), run 2 (warm, same
 * everything) is a genuine no-op (byte-identical cached-jar last-modified time AND SHA-256, never
 * wall-clock speed alone -- matching SBT-02's own bar), and run 3 (cache root deleted -- the negative
 * control) re-derives again under the SAME `(hash, kettleVersion, scalaVersion)` cache-key filename,
 * proving run 2's no-op was real caching and not a silently skipped task.
 *
 * `--no-daemon` throughout (unlike 28-03's deliberately persistent-daemon measurement): Mill's own
 * task-level caching is disk-based (content-hash-addressed `out/` directory), not daemon-memory-based, so
 * `--no-daemon` still exercises real cross-invocation caching while keeping this plan's runs independent
 * of 28-03's own daemon-persistence concern. Whether Mill's own task-level evaluator skips re-executing
 * the `compileClasspath`/`runClasspath` override `Task` body entirely on the warm run (vs. re-running it
 * and hitting `DerivedJarCache` internally) is MEASURED and RECORDED here, not assumed either way
 * (28-RESEARCH Pitfall 6) -- both are acceptable evidence of a no-op.
 */
class MillPluginCacheNoOpTest {
    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `a second consecutive real Mill build reuses the cached derived jar and never re-derives`(
        @TempDir temp: Path,
    ) {
        val launcher = MillPluginFixture.millLauncher()
        val publish = MillPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))

        val projectDir = Files.createDirectories(temp.resolve("project"))
        MillPluginFixture.writeDataEnumConsumer(
            projectDir = projectDir,
            pluginRepo = publish.repo,
            publishedCoordinate = publish.coordinate,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        // ONE isolation root reused by all three runs (coursier's own cache stays warm, the Kettle cache
        // dir under KETTLE_CACHE_DIR is the only variable under test).
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val cacheDir = temp.resolve("kettle-cache")
        val env = mapOf("KETTLE_CACHE_DIR" to cacheDir.toString())

        fun run(context: String) =
            ExternalLauncher.runMill(
                projectDir = projectDir,
                isolation = isolation,
                args = listOf("show", "probe.runClasspath"),
                extraFlags = listOf("--no-daemon"),
                timeoutMinutes = 25,
                launcher = launcher,
                extraEnv = env,
            ).requireSuccess(context)

        var verdictYes = true
        val failures = StringBuilder()
        fun fail(message: String) {
            verdictYes = false
            failures.appendLine(message)
        }

        val evidence = StringBuilder()
        evidence.appendLine(
            "mill=${MillPluginFixture.MILL_VERSION}-jvm scala=$scalaVersion kettle=$kettleVersion cacheDir=$cacheDir",
        )
        evidence.appendLine()

        // --- RUN 1 (cold) ---
        val run1 = run("mill show probe.runClasspath (run 1, cold)")

        evidence.appendLine("--- RUN 1 (cold) ---")
        run1.output.lines().filter { it.contains("Kettle:") }.forEach { evidence.appendLine(it) }
        evidence.appendLine()

        if (!run1.output.contains("Kettle: deriving [") ||
            !Regex("""Kettle: deriving \[.*\(cache miss key=""").containsMatchIn(run1.output)
        ) {
            fail(
                "run 1 (cold) did not log a cache-miss derivation line ('Kettle: deriving [<target>] <jar> " +
                    "(cache miss key=<sha256>)'):\n${run1.output}",
            )
        }
        // NOTE (measured, not a failure): unlike sbt's single shared `managedClasspath` override point,
        // Mill's `compileClasspath` and `runClasspath` are two independent overrides, and `show
        // probe.runClasspath` transitively evaluates BOTH within this ONE cold invocation (runClasspath
        // depends on `compile`, which depends on `compileClasspath`). `compileClasspath` genuinely
        // derives (cache miss); `runClasspath`'s own `DerivedJarCache` lookup then legitimately HITS
        // against the entry `compileClasspath` just stored, moments earlier, in the SAME subprocess --
        // this is real, correct within-run cache reuse (28-02's `carriesTasty` guard makes a genuine
        // double-derivation impossible), not evidence the cache was pre-warm. A "Kettle: cache hit ["
        // line appearing in run 1's own output is therefore expected and is NOT asserted against.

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
        val run2 = run("mill show probe.runClasspath (run 2, warm)")

        evidence.appendLine("--- RUN 2 (warm) ---")
        run2.output.lines().filter { it.contains("Kettle:") }.forEach { evidence.appendLine(it) }
        evidence.appendLine()

        if (run2.output.contains("Kettle: deriving [")) {
            fail("run 2 (warm cache) unexpectedly RE-DERIVED -- not a real cache hit:\n${run2.output}")
        }

        // Two real Mill-specific outcomes are BOTH acceptable no-op evidence (28-RESEARCH Pitfall 6,
        // MEASURED not assumed): (a) Mill's own task-level evaluator cache skips re-executing the
        // override Task body entirely, so NEITHER "Kettle: deriving" nor "Kettle: cache hit" appears at
        // all on run 2 (the Task never runs); or (b) the Task body re-runs but DerivedJarCache
        // short-circuits inside it, producing "Kettle: cache hit [". Record which one fired -- never assert.
        val run2CacheHitLogged = run2.output.contains("Kettle: cache hit [")
        val reExecutionFinding =
            if (run2CacheHitLogged) {
                "re-executed-with-cache-hit-log"
            } else {
                "skipped-entirely"
            }
        evidence.appendLine("Mill task-level re-execution on the warm run: $reExecutionFinding")
        evidence.appendLine()

        val mtime2 = entry?.let { Files.getLastModifiedTime(it) }
        val sha2 = entry?.let { LocalMavenRepoFixture.sha256(it) }
        if (mtime1 != null && mtime2 != null && mtime1 != mtime2) {
            fail("cache entry last-modified time CHANGED between run 1 ($mtime1) and run 2 ($mtime2) -- not a true no-op")
        }
        if (sha1 != null && sha2 != null && sha1 != sha2) {
            fail("cache entry SHA-256 CHANGED between run 1 ($sha1) and run 2 ($sha2) -- not a true no-op")
        }
        // Run 2 must also still succeed -- requireSuccess above already enforces this; the cached/landed
        // jar is genuinely usable, not merely present on disk.

        // --- RUN 3 (cache deleted; the negative control) ---
        deleteRecursively(cacheDir)
        // MEASURED FINDING (28-RESEARCH Pitfall 6): a bare re-run of "show probe.runClasspath" here is
        // NOT sufficient to force real re-derivation. Mill's OWN task-level evaluator cache is disk-based
        // (project-scoped `out/`, persisted across --no-daemon invocations of the SAME projectDir) and is
        // keyed on Task code + upstream Task results -- it has no static dependency edge on
        // KETTLE_CACHE_DIR (a plain `sys.env` read inside the Task body, not a declared Task input), so
        // deleting the EXTERNAL DerivedJarCache directory alone does not invalidate Mill's own cached
        // Task output; run 2's own "skipped-entirely" finding above already confirms this is the SAME
        // mechanism. `mill clean probe.runClasspath` (a real Mill task, forcing genuine re-evaluation --
        // see `mill --help`) is required first so this run's own Task body genuinely executes and reads
        // the now-deleted KETTLE_CACHE_DIR itself, rather than only proving DerivedJarCache would have
        // re-derived if ever consulted.
        ExternalLauncher.runMill(
            projectDir = projectDir,
            isolation = isolation,
            args = listOf("clean", "probe.runClasspath"),
            extraFlags = listOf("--no-daemon"),
            timeoutMinutes = 10,
            launcher = launcher,
            extraEnv = env,
        ).requireSuccess("mill clean probe.runClasspath (forcing genuine re-evaluation ahead of run 3)")
        val run3 = run("mill show probe.runClasspath (run 3, cache deleted)")

        evidence.appendLine("--- RUN 3 (cache deleted) ---")
        evidence.appendLine(
            "(preceded by 'mill clean probe.runClasspath' -- required to force genuine Task re-evaluation; " +
                "see the measured finding above)",
        )
        run3.output.lines().filter { it.contains("Kettle:") }.forEach { evidence.appendLine(it) }
        evidence.appendLine()

        if (!run3.output.contains("Kettle: deriving [")) {
            fail(
                "run 3 (cache deleted, Mill's own task cache also force-cleaned) did NOT re-derive -- run " +
                    "2's no-op may not be real DerivedJarCache caching:\n${run3.output}",
            )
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
        // (hash, kettleVersion, scalaVersion) triple MILL-02's evidence must name literally.
        evidence.appendLine("cache-entry filename:")
        evidence.appendLine(entryName ?: "(no cache entry captured after run 1)")
        evidence.appendLine()
        evidence.appendLine("run 1: lastModified=$mtime1 sha256=$sha1")
        evidence.appendLine("run 2: lastModified=$mtime2 sha256=$sha2")
        evidence.appendLine("run 3: lastModified=$mtime3 sha256=$sha3")
        evidence.appendLine()

        val verdictLine = "MILL-02 second consecutive build is a no-op: " + if (verdictYes) "PASS" else "FAIL"
        evidence.appendLine(verdictLine)
        if (!verdictYes) {
            evidence.appendLine()
            evidence.appendLine("failure detail:")
            evidence.appendLine(failures.toString())
        }

        ExternalLauncher.recordMillEvidence("28-04-mill02-cache-noop.txt", evidence.toString())

        // Per plan discipline: if run 2 re-derives (or any other bar above is missed), do NOT relax the
        // assertion -- the evidence is already committed above; let this assertion FAIL.
        assertTrue(verdictYes, "MILL-02 cache no-op check failed -- see committed evidence for detail:\n$failures")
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
