package dev.kettle.gradle.spike

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * The GAV-identical shadow-Maven-repository idea, measured against the coursier that sbt actually
 * bundles. Research EXPECTS a NO-GO (coursier verifies checksums against the original coordinate's
 * published hash and eagerly caches per coordinate). A NO-GO is a valid, planned-for result that confirms
 * each build tool needs its own classpath-task/target override. This class does not try to make the
 * shadow win; it records what happens.
 */
class ShadowMavenRepoProbeTest {
    @Test
    fun `with a byte-divergent shadow repo prepended, a clean-cache resolve picks one jar and its hash is recorded`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val work = Files.createDirectories(temp.resolve("work"))
        val originalRepo = Files.createDirectories(temp.resolve("original-repo"))
        val shadowRepo = Files.createDirectories(temp.resolve("shadow-repo"))
        val projectDir = Files.createDirectories(temp.resolve("project"))
        val isolationDir = Files.createDirectories(temp.resolve("isolation"))

        val originalJar = LocalMavenRepoFixture.buildMarkerJar(work, "ORIGINAL")
        val shadowJar = LocalMavenRepoFixture.buildMarkerJar(work, "SHADOW")
        val originalSha256 = LocalMavenRepoFixture.sha256(originalJar)
        val shadowSha256 = LocalMavenRepoFixture.sha256(shadowJar)
        assertNotEquals(
            originalSha256,
            shadowSha256,
            "a probe over accidentally-identical bytes proves nothing -- the two marker jars must be byte-divergent",
        )

        LocalMavenRepoFixture.publishJar(repoRoot = originalRepo, artifact = "foo", version = "1.0", jar = originalJar)
        LocalMavenRepoFixture.publishJar(repoRoot = shadowRepo, artifact = "foo", version = "1.0", jar = shadowJar)

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val isolation = ExternalLauncher.isolationRoot(isolationDir)
        val coursierCache = isolation.resolve("csr")

        SbtScratchProject.writeShadowRepoProbe(
            projectDir = projectDir,
            originalRepo = originalRepo,
            shadowRepo = shadowRepo,
            coursierCache = coursierCache,
            scalaVersion = scalaVersion,
        )

        val result = ExternalLauncher.runSbt(
            projectDir,
            isolation,
            ["export Compile / externalDependencyClasspath"],
        )

        val csrEntriesAfterRun = Files.list(coursierCache).use { it.toList() }
        withClue(
            "the isolated coursier cache directory $coursierCache is empty after the run -- isolation was not proven, only claimed",
        ) {
            csrEntriesAfterRun.shouldNotBeEmpty()
        }

        val winner: String
        val resolvedShaLine: String
        if (result.succeeded) {
            val resolvedJar = resolvedFooJar(result.output)
            val resolvedSha256 = LocalMavenRepoFixture.sha256(resolvedJar)
            withClue(
                "resolved foo-1.0.jar's sha256 matches NEITHER source jar -- something else entirely was resolved. resolved path: $resolvedJar",
            ) {
                resolvedSha256 shouldBeIn listOf(shadowSha256, originalSha256)
            }
            winner = if (resolvedSha256 == shadowSha256) "SHADOW" else "ORIGINAL"
            resolvedShaLine = "resolved sha256 = $resolvedSha256"
        } else {
            val classifiedFailurePattern =
                Regex("not found|unresolved|error downloading|checksum", RegexOption.IGNORE_CASE)
            withClue("sbt export failed with an UNCLASSIFIED error -- this is not a measurement, it is a broken probe") {
                result.output shouldContain classifiedFailurePattern
            }
            winner = "RESOLUTION-FAILED"
            resolvedShaLine = "resolved sha256 = RESOLUTION-FAILED"
        }

        val evidence = buildString {
            appendLine("original sha256 = $originalSha256")
            appendLine("shadow   sha256 = $shadowSha256")
            appendLine(resolvedShaLine)
            appendLine("FC-2.1 winner: $winner")
            appendLine()
            appendLine("resolvers used (shadow PREPENDED before original; Central appended LAST, only")
            appendLine("services scala3-library -- com.example:foo:1.0 is not on Central):")
            appendLine("""  "shadow" at "${shadowRepo.toUri()}"""")
            appendLine("""  "original" at "${originalRepo.toUri()}"""")
            appendLine("""  Resolver.mavenCentral""")
            appendLine()
            appendLine(
                "isolated coursier cache dir non-empty after run: yes (${csrEntriesAfterRun.size} top-level entries)",
            )
            appendLine()
            appendLine("--- full sbt output ---")
            appendLine(result.output)
        }
        ExternalLauncher.recordEvidence("26-04-fc21-clean-resolve.txt", evidence)
    }

    @Test
    fun `a shadow jar carrying the original's published sha1 produces a recorded coursier outcome`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val work = Files.createDirectories(temp.resolve("work"))
        val originalRepo = Files.createDirectories(temp.resolve("original-repo"))
        val shadowRepo = Files.createDirectories(temp.resolve("shadow-repo"))
        val projectDir = Files.createDirectories(temp.resolve("project"))
        val isolationDir = Files.createDirectories(temp.resolve("isolation"))

        val originalJar = LocalMavenRepoFixture.buildMarkerJar(work, "ORIGINAL")
        val shadowJar = LocalMavenRepoFixture.buildMarkerJar(work, "SHADOW")
        val originalSha256 = LocalMavenRepoFixture.sha256(originalJar)
        val shadowSha256 = LocalMavenRepoFixture.sha256(shadowJar)

        LocalMavenRepoFixture.publishJar(repoRoot = originalRepo, artifact = "foo", version = "1.0", jar = originalJar)
        // MISMATCHED: the shadow's .sha1/.md5 sidecars carry the ORIGINAL's digests while the actually
        // published bytes are the SHADOW's -- the exact shape FC-2.2 needs.
        LocalMavenRepoFixture.publishJar(
            repoRoot = shadowRepo,
            artifact = "foo",
            version = "1.0",
            jar = shadowJar,
            checksumMode = LocalMavenRepoFixture.ChecksumMode.MISMATCHED,
            checksumSourceJar = originalJar,
        )

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        // Fresh isolation root + fresh csrCacheDirectory -- a cold cache: a warm cache can mask
        // a mismatch that a cold cache would surface, or vice versa; this test is explicitly the cold-cache leg.
        val isolation = ExternalLauncher.isolationRoot(isolationDir)
        val coursierCache = isolation.resolve("csr")

        SbtScratchProject.writeShadowRepoProbe(
            projectDir = projectDir,
            originalRepo = originalRepo,
            shadowRepo = shadowRepo,
            coursierCache = coursierCache,
            scalaVersion = scalaVersion,
        )

        val result = ExternalLauncher.runSbt(
            projectDir,
            isolation,
            ["export Compile / externalDependencyClasspath"],
        )
        // Deliberately NOT requireSuccess -- both a hard checksum failure and a silent resolve are valid
        // measured outcomes here; only an UNEXPLAINED failure is not.

        val outcomeLine: String
        if (!result.succeeded && result.output.contains("checksum", ignoreCase = true)) {
            outcomeLine = "FC-2.2 outcome: CHECKSUM-HARD-FAIL (exit=${result.exitCode})"
        } else if (result.succeeded) {
            val resolvedJar = resolvedFooJar(result.output)
            val resolvedSha256 = LocalMavenRepoFixture.sha256(resolvedJar)
            val matches = when (resolvedSha256) {
                shadowSha256 -> {
                    "SHADOW"
                }

                originalSha256 -> {
                    "ORIGINAL"
                }

                else -> {
                    throw AssertionError(
                        "resolved foo-1.0.jar's sha256 ($resolvedSha256) matches NEITHER source jar. resolved path: $resolvedJar",
                    )
                }
            }
            outcomeLine = "FC-2.2 outcome: SILENT-RESOLVE resolved-sha256=$resolvedSha256 matches=$matches"
        } else {
            throw AssertionError(
                "sbt export failed WITHOUT mentioning 'checksum' -- an unexplained failure is not a measurement. " +
                    "exit=${result.exitCode}\n--- output ---\n${result.output}",
            )
        }

        val evidence = buildString {
            appendLine("original sha256 = $originalSha256")
            appendLine("shadow   sha256 = $shadowSha256")
            appendLine(
                "shadow published .sha1 (deliberately == original's, per MISMATCHED mode) confirmed by LocalMavenRepoFixture",
            )
            appendLine(outcomeLine)
            appendLine()
            appendLine("--- full sbt output ---")
            appendLine(result.output)
        }
        ExternalLauncher.recordEvidence("26-04-fc22-checksum-mismatch.txt", evidence)
    }

    @Test
    fun `a warm coursier cache records whether a newly-added shadow repo ever wins`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val work = Files.createDirectories(temp.resolve("work"))
        val originalRepo = Files.createDirectories(temp.resolve("original-repo"))
        val shadowRepo = Files.createDirectories(temp.resolve("shadow-repo"))
        val projectDir = Files.createDirectories(temp.resolve("project"))
        val isolationDir = Files.createDirectories(temp.resolve("isolation"))

        val originalJar = LocalMavenRepoFixture.buildMarkerJar(work, "ORIGINAL")
        val shadowJar = LocalMavenRepoFixture.buildMarkerJar(work, "SHADOW")
        val originalSha256 = LocalMavenRepoFixture.sha256(originalJar)
        val shadowSha256 = LocalMavenRepoFixture.sha256(shadowJar)

        LocalMavenRepoFixture.publishJar(repoRoot = originalRepo, artifact = "foo", version = "1.0", jar = originalJar)
        LocalMavenRepoFixture.publishJar(repoRoot = shadowRepo, artifact = "foo", version = "1.0", jar = shadowJar)

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        // ONE isolation root, ONE coursier cache directory, used across BOTH runs below -- otherwise
        // "warm" is a claim, not a measurement.
        val isolation = ExternalLauncher.isolationRoot(isolationDir)
        val warmCache = isolation.resolve("csr")

        // --- Cold run (original only -- the "shadow" resolver entry is OMITTED). ---
        SbtScratchProject.writeShadowRepoProbe(
            projectDir = projectDir,
            originalRepo = originalRepo,
            shadowRepo = null,
            coursierCache = warmCache,
            scalaVersion = scalaVersion,
        )
        val coldRunResult = ExternalLauncher.runSbt(
            projectDir,
            isolation,
            ["export Compile / externalDependencyClasspath"],
        )
        coldRunResult.requireSuccess("warm-cache cold run")

        val csrEntriesAfterColdRun = Files.list(warmCache).use { it.toList() }
        withClue("the coursier cache dir $warmCache is empty after the cold run -- the warm-up never genuinely populated it") {
            csrEntriesAfterColdRun.shouldNotBeEmpty()
        }

        val hashBefore = LocalMavenRepoFixture.sha256(resolvedFooJar(coldRunResult.output))
        assertEquals(
            originalSha256,
            hashBefore,
            "the cold run (original-only) did not resolve the original jar -- the warm-up itself did not genuinely cache it",
        )

        // --- Warm run (shadow prepended) -- SAME projectDir, SAME warmCache, SAME isolation root. ---
        SbtScratchProject.writeShadowRepoProbe(
            projectDir = projectDir,
            originalRepo = originalRepo,
            shadowRepo = shadowRepo,
            coursierCache = warmCache,
            scalaVersion = scalaVersion,
        )
        val warmRunResult = ExternalLauncher.runSbt(
            projectDir,
            isolation,
            ["export Compile / externalDependencyClasspath"],
        )
        warmRunResult.requireSuccess("warm-cache warm run")

        val hashAfter = LocalMavenRepoFixture.sha256(resolvedFooJar(warmRunResult.output))
        withClue("the warm run's resolved foo-1.0.jar sha256 matches NEITHER source jar") {
            hashAfter shouldBeIn listOf(originalSha256, shadowSha256)
        }
        val outcome = if (hashAfter == shadowSha256) "SHADOW-WON-WARM" else "ORIGINAL-STILL-WINS-WARM"

        val evidence = buildString {
            appendLine("original sha256 = $originalSha256")
            appendLine("shadow   sha256 = $shadowSha256")
            appendLine("hash before adding shadow = $hashBefore")
            appendLine("hash after  adding shadow = $hashAfter")
            appendLine("FC-2.3 outcome: $outcome")
            appendLine()
            appendLine(
                "coursier cache directory shared across both runs: $warmCache " +
                    "(${csrEntriesAfterColdRun.size} top-level entries present after the cold run, before the warm run)",
            )
            appendLine()
            appendLine("--- cold run sbt output ---")
            appendLine(coldRunResult.output)
            appendLine()
            appendLine("--- warm run sbt output ---")
            appendLine(warmRunResult.output)
        }
        ExternalLauncher.recordEvidence("26-04-fc23-warm-cache.txt", evidence)
    }
}

/**
 * Extracts the single resolved `foo-1.0.jar` path from an `export Compile / externalDependencyClasspath`
 * dump. `sbt export` prints ONLY the requested value as one path-separator-joined line -- split every
 * output line on [File.pathSeparator], keep entries ending in `foo-1.0.jar`, and require exactly one
 * distinct path (a probe that finds zero or more than one proves nothing about which bytes won).
 */
private fun resolvedFooJar(output: String): Path {
    val fooJarPaths = output
        .lines()
        .flatMap { it.split(File.pathSeparatorChar) }
        .map { it.trim() }
        .filter { it.endsWith("foo-1.0.jar") }
        .distinct()
    check(fooJarPaths.size == 1) {
        "expected exactly one distinct foo-1.0.jar path on the classpath, found ${fooJarPaths.size}: $fooJarPaths\n--- full output ---\n$output"
    }
    return Path.of(fooJarPaths.single())
}
