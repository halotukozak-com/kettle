package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Wave-0 combined sanity probe for Phase 26 (mirrors `ConsumerTransformSanityProbeTest`'s KDoc
 * discipline): proves [ExternalLauncher] + [SbtScratchProject] + [MillScratchProject] +
 * [LocalMavenRepoFixture] genuinely drive the REAL `sbt` and `mill` launchers before 26-02/03/04 build
 * measurements on top of an unverified harness.
 *
 * FIRST RUN DOWNLOADS TOOLCHAINS -- expect several minutes on the first `runSbt`. The 10-minute default
 * timeout is not shortened. If a download fails, that output IS the finding: it is recorded and reported,
 * never silently weakened into a passing assertion.
 */
class SpikeHarnessSmokeTest {
    @Test
    fun `a real sbt build resolves a fixture jar from a local file repo`(
        @TempDir fixtureRepoDir: Path,
        @TempDir isolationDir: Path,
        @TempDir projectDir: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val fixtureJar =
            Path.of(
                requireNotNull(System.getProperty("kettle.dataEnumSealedFixture.jar")) {
                    "kettle.dataEnumSealedFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
                }.substringBefore(File.pathSeparatorChar),
            )
        LocalMavenRepoFixture.publishJar(
            repoRoot = fixtureRepoDir,
            group = SbtScratchProject.FIXTURE_GROUP,
            artifact = SbtScratchProject.FIXTURE_NAME,
            version = SbtScratchProject.FIXTURE_VERSION,
            jar = fixtureJar,
        )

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
        val result = ExternalLauncher.runSbt(projectDir, isolation, listOf("export Compile / fullClasspath"))
        result.requireSuccess("sbt export Compile / fullClasspath")

        assertTrue(
            result.output.contains("kettle-dataenum-fixture-1.0.jar"),
            "expected the fixture jar on Compile/fullClasspath, output:\n${result.output}",
        )

        ExternalLauncher.recordEvidence("26-01-sbt-harness-smoke.txt", result.output)
    }

    @Test
    fun `the real mill launcher runs and reports its version`(
        @TempDir isolationDir: Path,
        @TempDir projectDir: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.MILL_LAUNCHER_PROPERTY)

        val isolation = ExternalLauncher.isolationRoot(isolationDir)
        val result = ExternalLauncher.runMill(projectDir, isolation, listOf("--version"))
        result.requireSuccess("mill --version")

        assertTrue(
            Regex("""\d+\.\d+\.\d+""").containsMatchIn(result.output),
            "expected a x.y.z version string in mill --version output:\n${result.output}",
        )

        ExternalLauncher.recordEvidence("26-01-mill-version.txt", result.output)
    }

    @Test
    fun `a mismatched-checksum publication really carries the other jar's sha1`(
        @TempDir workDir: Path,
        @TempDir repoRoot: Path,
    ) {
        val originalJar = LocalMavenRepoFixture.buildMarkerJar(workDir, "ORIGINAL")
        val shadowJar = LocalMavenRepoFixture.buildMarkerJar(workDir, "SHADOW")

        val publishedJar =
            LocalMavenRepoFixture.publishJar(
                repoRoot = repoRoot,
                artifact = "foo",
                version = "1.0",
                jar = shadowJar,
                checksumMode = LocalMavenRepoFixture.ChecksumMode.MISMATCHED,
                checksumSourceJar = originalJar,
            )

        val publishedSha1 = Files.readString(Path.of("$publishedJar.sha1"))
        val originalSha1 = LocalMavenRepoFixture.sha1(originalJar)
        val shadowBytesSha1 = LocalMavenRepoFixture.sha1(shadowJar)

        assertTrue(publishedSha1 == originalSha1, "expected the published .sha1 to equal the ORIGINAL jar's sha1")
        assertFalse(
            publishedSha1 == shadowBytesSha1,
            "the published .sha1 must NOT equal the actually-published (SHADOW) bytes' own sha1",
        )
    }

    @Test
    fun `an absent launcher skips but a failing launcher fails loudly`(
        @TempDir isolationDir: Path,
        @TempDir emptyProjectDir: Path,
    ) {
        assertNull(
            ExternalLauncher.launcherOrNull("kettle.spike.nonexistentLauncher"),
            "a system property that was never set must resolve to no launcher",
        )

        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val isolation = ExternalLauncher.isolationRoot(isolationDir)
        val result = ExternalLauncher.runSbt(emptyProjectDir, isolation, listOf("thisCommandDoesNotExist"))

        assertFalse(result.succeeded, "a bogus sbt command must NOT be reported as success")
        assertTrue(
            result.output.isNotBlank(),
            "a failing launcher run must still carry captured output, never swallowed",
        )

        ExternalLauncher.recordEvidence("26-01-loud-failure-control.txt", result.output)
    }
}
