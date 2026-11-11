package dev.kettle.gradle.spike

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Covers the tool classpath the sbt probe falls back to when sbt cannot resolve a unique-versioned
 * snapshot itself: the coordinate must really resolve, transitively, from the build-local Maven repo.
 */
class ConsumerToolClasspathResolverTest {
    @Test
    fun `every resolved entry is a real file on disk and the closure is not a stub`() {
        withClue("expected a transitive closure of at least 10 jars, got ${sharedResolution.size}: $sharedResolution") {
            sharedResolution.size shouldBeGreaterThanOrEqualTo 10
        }
        val missing = sharedResolution.filterNot { Files.isRegularFile(it) }
        assertEquals(
            emptyList<Path>(),
            missing,
            "resolver returned paths that are not files on disk -- a silently empty or phantom classpath",
        )
    }

    @Test
    fun `the kettle-consumer artifact itself resolved exactly once`() {
        val consumerJars = sharedResolution.filter {
            val name = it.fileName.toString()
            name.startsWith("kettle-consumer-") && name.endsWith(".jar")
        }
        assertEquals(
            1,
            consumerJars.size,
            "expected exactly one kettle-consumer-*.jar from the published POM, got: $consumerJars",
        )
    }

    @Test
    fun `the closure carries the external jars a directory glob would miss`() {
        val names = sharedResolution.map { it.fileName.toString() }
        withClue("no asm-*.jar in the resolved closure -- the transitive resolution did not happen. entries: $names") {
            names shouldExist { it.startsWith("asm-") && it.endsWith(".jar") }
        }
        withClue(
            "no kotlin-metadata-jvm-*.jar in the resolved closure -- the transitive resolution did not " +
                "happen. entries: $names",
        ) {
            names shouldExist { it.startsWith("kotlin-metadata-jvm-") && it.endsWith(".jar") }
        }
    }

    @Test
    fun `an unresolvable version fails loudly instead of returning an empty list`(
        @TempDir workDir: Path,
    ) {
        assertThrows<Throwable> {
            ConsumerToolClasspathResolver.resolve(
                workDir = workDir,
                kettleTestRepo = kettleTestRepo,
                kettleVersion = "0.0.0-does-not-exist",
            )
        }
    }

    companion {
        private val kettleTestRepo: Path
            get() = Path.of(
                requireNotNull(System.getProperty("kettle.testRepo")) {
                    "kettle.testRepo is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
                },
            )

        private val kettleVersion: String
            get() = requireNotNull(System.getProperty("kettle.version")) {
                "kettle.version is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            }

        /** One nested build serves the three assertions about its result; the fourth needs its own. */
        private val sharedResolution: List<Path> by lazy {
            ConsumerToolClasspathResolver.resolve(
                workDir = Files.createTempDirectory("kettle-tool-classpath-probe"),
                kettleTestRepo = kettleTestRepo,
                kettleVersion = kettleVersion,
            )
        }
    }
}
