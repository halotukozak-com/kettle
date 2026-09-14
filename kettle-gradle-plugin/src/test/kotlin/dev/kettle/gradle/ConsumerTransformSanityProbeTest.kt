package dev.kettle.gradle

import dev.kettle.gradle.support.KettleConsumerSampleProject
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * The cheap Wave-0 combined sanity probe (23-RESEARCH.md Open Question 1): a single leg, `compileScala`
 * only, no JVM execution yet (that is 23-02's job) -- proves the built-in `scala` plugin and the real
 * `dev.kettle.derived` transform work together in ONE project before any richer acceptance test is built
 * on top of an unverified combination.
 */
class ConsumerTransformSanityProbeTest {
    @Test
    fun `the scala plugin and the real dev-kettle-derived transform compile together in one project`(
        @TempDir projectDir: Path,
    ) {
        KettleConsumerSampleProject.write(projectDir)
        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir.toFile())
                .withArguments("compileScala", "kettleResolveCompileClasspath", "--stacktrace")
                .forwardOutput()
                .build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":compileScala")?.outcome, result.output)

        val resolved = KettleConsumerSampleProject.resolvedCompileClasspathDir(projectDir)
        val files = Files.list(resolved).use { it.toList() }
        val derivedJar = files.singleOrNull { it.fileName.toString().endsWith("-kettle-derived.jar") }
        assertTrue(
            derivedJar != null,
            "expected exactly one *-kettle-derived.jar on the resolved compileClasspath, found: $files",
        )

        val entries = ZipFile(derivedJar!!.toFile()).use { zip -> zip.stream().map { it.name }.toList() }
        assertTrue(
            entries.any {
                it.endsWith(".tasty")
            },
            "derived jar has no .tasty entry -- ConsumerMain did not run for real. entries: $entries",
        )
        assertTrue(entries.any { it == "kettle/dataenum/Money.class" }, "derived jar entries: $entries")
    }
}
