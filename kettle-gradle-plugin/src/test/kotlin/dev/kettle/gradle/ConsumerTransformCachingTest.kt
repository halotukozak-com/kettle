package dev.kettle.gradle

import dev.kettle.gradle.support.KettleConsumerSampleProject
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path

/**
 * DELIVER-02's cache-key mechanics, proven with real, isolated-Gradle-user-home `GradleRunner` builds
 * (23-RESEARCH.md §"DELIVER-02 cache-key mechanics"):
 *
 *  1. a second consecutive build of the same consumer project does NOT re-run the transform;
 *  2. touching an unrelated source file does NOT re-run the transform;
 *  3. a dependency-jar content-hash change re-runs the transform for that jar (cache MISS on the new hash);
 *  4. a Scala-version `@Input`-parameter change re-runs the transform (cache MISS on the differing parameter,
 *     even though the jar's content hash is identical) — DELIVER-02's "every derived jar regenerates".
 *
 * Each scenario uses a fresh `@TempDir` Gradle user home via [GradleRunner.withTestKitDir] so a warm
 * developer/CI machine transform cache (which lives in the real global `~/.gradle/caches/.../transforms/`)
 * cannot mask a broken cache key — e.g. forgetting to declare the Scala-version parameter as `@Input` would
 * silently share one derived jar across both matrix legs on a warm machine, and only an isolated user home
 * forces a real first-execution measurement.
 *
 * The transform-run signal is the side-effecting print marker `ConsumerMain` already prints
 * (`"Kettle: derived ..."`, once per real derivation — confirmed in 23-01/23-02); its count in
 * `BuildResult.output` drops to zero when the transform is served from the cache. This is a
 * transform-cache-invalidation measurement, NOT a claim about Zinc per-file incremental granularity (which
 * this phase deliberately did not measure).
 *
 * Runs on whichever single Scala 3 leg `-PscalaTestVersion` selects (default `kettleScalaLatestVersion`);
 * never run two nested `GradleRunner` builds concurrently.
 */
class ConsumerTransformCachingTest {
    private fun runner(
        projectDir: Path,
        gradleUserHome: Path,
        vararg args: String,
    ): GradleRunner = GradleRunner
        .create()
        .withProjectDir(projectDir.toFile())
        .withTestKitDir(gradleUserHome.toFile())
        .withArguments(*args, "--stacktrace")
        // debug: runs the build in this JVM instead of forking a daemon, so nothing outlives the test
        // method to hold a lock under gradleUserHome/caches when JUnit auto-deletes the @TempDir.
        .withDebug(true)
        .forwardOutput()

    private fun markerCount(output: String): Int = output.split("Kettle: derived").size - 1

    @Test
    fun `a second consecutive build does not re-run the transform`(
        @TempDir projectDir: Path,
        @TempDir gradleUserHome: Path,
    ) {
        KettleConsumerSampleProject.write(projectDir)
        val first = runner(projectDir, gradleUserHome, "compileScala").build()
        assertEquals(TaskOutcome.SUCCESS, first.task(":compileScala")?.outcome, first.output)
        assertTrue(markerCount(first.output) >= 1, "first build never ran the transform:\n${first.output}")

        val second = runner(projectDir, gradleUserHome, "compileScala").build()
        assertEquals(TaskOutcome.UP_TO_DATE, second.task(":compileScala")?.outcome, second.output)
        assertEquals(
            0,
            markerCount(second.output),
            "the transform re-ran on an unchanged second build:\n${second.output}",
        )
    }

    @Test
    fun `touching an unrelated source file does not re-run the transform`(
        @TempDir projectDir: Path,
        @TempDir gradleUserHome: Path,
    ) {
        KettleConsumerSampleProject.write(projectDir)
        runner(projectDir, gradleUserHome, "compileScala").build()

        val unrelated = projectDir.resolve("src/main/scala/kettle/consumer/transform/Unrelated.scala")
        Files.writeString(unrelated, "package kettle.consumer.transform\nobject Unrelated\n")

        val second = runner(projectDir, gradleUserHome, "compileScala").build()
        assertEquals(TaskOutcome.SUCCESS, second.task(":compileScala")?.outcome, second.output)
        assertEquals(
            0,
            markerCount(second.output),
            "an unrelated source touch re-ran the transform:\n${second.output}",
        )
    }

    private val fixtureJar: Path
        get() = Path.of(
            requireNotNull(System.getProperty("kettle.dataEnumSealedFixture.jar")) {
                "kettle.dataEnumSealedFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            },
        )

    /**
     * A byte-different copy of the fixture jar carrying the SAME `kettle.dataenum.Money` class: the
     * resolved-fixture jar is copied, then one harmless extra zip entry
     * (`META-INF/kettle-bump-marker.txt`) is appended in place via the jar `FileSystem`. Gradle's
     * transform identity folds in the `@InputArtifact` content hash, so this copy is a cache MISS.
     */
    private fun bumpedCopyOf(original: Path, dest: Path,): Path {
        Files.copy(original, dest)
        FileSystems.newFileSystem(URI.create("jar:" + dest.toUri()), emptyMap<String, Any>()).use { fs ->
            val marker = fs.getPath("/META-INF/kettle-bump-marker.txt")
            Files.createDirectories(marker.parent)
            Files.writeString(marker, "content-hash bump for DELIVER-02 cache-miss proof\n")
        }
        return dest
    }

    @Test
    fun `a dependency jar content-hash change re-runs the transform for that jar`(
        @TempDir projectA: Path,
        @TempDir projectB: Path,
        @TempDir bumpDir: Path,
        @TempDir gradleUserHome: Path,
    ) {
        // Build A: the original fixture jar populates the shared isolated transform cache.
        KettleConsumerSampleProject.write(projectA, fixtureJar = fixtureJar)
        val a = runner(projectA, gradleUserHome, "compileScala").build()
        assertEquals(TaskOutcome.SUCCESS, a.task(":compileScala")?.outcome, a.output)
        assertTrue(markerCount(a.output) >= 1, "build A never ran the transform:\n${a.output}")

        // Build B: a byte-different (same Money class) copy, SAME Gradle user home as build A.
        val bumped = bumpedCopyOf(fixtureJar, bumpDir.resolve("kettle-dataenum-fixture-bumped.jar"))
        KettleConsumerSampleProject.write(projectB, fixtureJar = bumped)
        val b = runner(projectB, gradleUserHome, "compileScala").build()
        assertEquals(TaskOutcome.SUCCESS, b.task(":compileScala")?.outcome, b.output)
        assertTrue(
            markerCount(b.output) >= 1,
            "the new jar content hash was a cache HIT — the transform did not re-run for the changed jar:\n${b.output}",
        )
    }

    @Test
    fun `a Scala-version parameter change re-runs the transform`(
        @TempDir projectLts: Path,
        @TempDir projectLatest: Path,
        @TempDir gradleUserHome: Path,
    ) {
        // Two projects, IDENTICAL fixture jar (identical content hash), differing only in the Scala
        // version the plugin forwards to the transform as an @Input parameter — SAME Gradle user home.
        KettleConsumerSampleProject.write(projectLts, fixtureJar = fixtureJar, scalaVersion = "3.3.8")
        val lts = runner(projectLts, gradleUserHome, "compileScala").build()
        assertEquals(TaskOutcome.SUCCESS, lts.task(":compileScala")?.outcome, lts.output)
        assertTrue(markerCount(lts.output) >= 1, "the 3.3.8 build never ran the transform:\n${lts.output}")

        KettleConsumerSampleProject.write(projectLatest, fixtureJar = fixtureJar, scalaVersion = "3.8.4")
        val latest = runner(projectLatest, gradleUserHome, "compileScala").build()
        assertEquals(TaskOutcome.SUCCESS, latest.task(":compileScala")?.outcome, latest.output)
        assertTrue(
            markerCount(latest.output) >= 1,
            "the differing scalaVersion @Input parameter was a cache HIT — a broken cache key would " +
                "share one derived jar across both Scala 3 legs:\n${latest.output}",
        )
    }
}
