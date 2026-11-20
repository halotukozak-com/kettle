package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.millJvmVersion
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotBeBlank
import org.junit.jupiter.api.Tag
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
@Tag("external-launcher")
class SpikeHarnessSmokeTest {
    @Test
    fun `a real sbt build resolves a fixture jar from a local file repo`(
        @TempDir fixtureRepoDir: Path,
        @TempDir isolationDir: Path,
        @TempDir projectDir: Path,
    ) {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val fixtureJar = Path.of(
            withClue(
                "kettle.dataEnumSealedFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
            ) {
                System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
            }.substringBefore(File.pathSeparatorChar),
        )
        LocalMavenRepoFixture.publishJar(
            repoRoot = fixtureRepoDir,
            group = SbtScratchProject.FIXTURE_GROUP,
            artifact = SbtScratchProject.FIXTURE_NAME,
            version = SbtScratchProject.FIXTURE_VERSION,
            jar = fixtureJar,
        )

        val kettleTestRepo = Path.of(System.getProperty("kettle.testRepo").shouldNotBeNull())
        val kettleVersion = System.getProperty("kettle.version").shouldNotBeNull()
        val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        val kotlinVersion = System.getProperty("kettle.kotlinVersion").shouldNotBeNull()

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

        result.output shouldContain "kettle-dataenum-fixture-1.0.jar"

        ExternalLauncher.recordEvidence("26-01-sbt-harness-smoke.txt", result.output)
    }

    @Test
    fun `the real mill launcher runs and reports its version`(
        @TempDir isolationDir: Path,
        @TempDir projectDir: Path,
    ) {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.MILL_LAUNCHER_PROPERTY)

        val isolation = ExternalLauncher.isolationRoot(isolationDir)
        Files.writeString(projectDir.resolve(".mill-version"), millJvmVersion(MillPluginFixture.MILL_VERSION))
        val result = ExternalLauncher.runMill(projectDir, isolation, ["--version"])
        result.requireSuccess("mill --version")

        result.output shouldContain Regex("""\d+\.\d+\.\d+""")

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

        publishedSha1 shouldEqual originalSha1
        publishedSha1 shouldNotEqual shadowBytesSha1
    }

    @Test
    fun `an absent launcher skips but a failing launcher fails loudly`(
        @TempDir isolationDir: Path,
        @TempDir emptyProjectDir: Path,
    ) {
        ExternalLauncher.launcherOrNull("kettle.spike.nonexistentLauncher").shouldBeNull()

        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val isolation = ExternalLauncher.isolationRoot(isolationDir)
        val result = ExternalLauncher.runSbt(emptyProjectDir, isolation, listOf("thisCommandDoesNotExist"))

        result.succeeded.shouldBeFalse()
        result.output.shouldNotBeBlank()

        ExternalLauncher.recordEvidence("26-01-loud-failure-control.txt", result.output)
    }
}
