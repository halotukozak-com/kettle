package dev.kettle.gradle.spike

import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotBeBlank
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * The combined sanity probe for the external-launcher harness (mirrors `ConsumerTransformSanityProbeTest`'s
 * KDoc discipline): proves [ExternalLauncher] + [SbtScratchProject] + [MillScratchProject] +
 * [LocalMavenRepoFixture] genuinely drive the REAL `sbt` and `mill` launchers before building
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

        val fixtureJar = Path.of(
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
        val result = ExternalLauncher.runSbt(projectDir, isolation, ["export Compile / fullClasspath"])
        result.requireSuccess("sbt export Compile / fullClasspath")

        withClue("expected the fixture jar on Compile/fullClasspath") {
            result.output shouldContain "kettle-dataenum-fixture-1.0.jar"
        }

        ExternalLauncher.recordEvidence("26-01-sbt-harness-smoke.txt", result.output)
    }

    @Test
    fun `the real mill launcher runs and reports its version`(
        @TempDir isolationDir: Path,
        @TempDir projectDir: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.MILL_LAUNCHER_PROPERTY)

        val isolation = ExternalLauncher.isolationRoot(isolationDir)
        val result = ExternalLauncher.runMill(projectDir, isolation, ["--version"])
        result.requireSuccess("mill --version")

        withClue("expected a x.y.z version string in mill --version output") {
            result.output shouldContain Regex("""\d+\.\d+\.\d+""")
        }

        ExternalLauncher.recordEvidence("26-01-mill-version.txt", result.output)
    }

    @Test
    fun `a mismatched-checksum publication really carries the other jar's sha1`(
        @TempDir workDir: Path,
        @TempDir repoRoot: Path,
    ) {
        val originalJar = LocalMavenRepoFixture.buildMarkerJar(workDir, "ORIGINAL")
        val shadowJar = LocalMavenRepoFixture.buildMarkerJar(workDir, "SHADOW")

        val publishedJar = LocalMavenRepoFixture.publishJar(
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

        withClue("expected the published .sha1 to equal the ORIGINAL jar's sha1") {
            publishedSha1 shouldBe originalSha1
        }
        withClue("the published .sha1 must NOT equal the actually-published (SHADOW) bytes' own sha1") {
            publishedSha1 shouldNotBe shadowBytesSha1
        }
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

        withClue("a bogus sbt command must NOT be reported as success") { result.succeeded.shouldBeFalse() }
        withClue("a failing launcher run must still carry captured output, never swallowed") {
            result.output.shouldNotBeBlank()
        }

        ExternalLauncher.recordEvidence("26-01-loud-failure-control.txt", result.output)
    }
}
