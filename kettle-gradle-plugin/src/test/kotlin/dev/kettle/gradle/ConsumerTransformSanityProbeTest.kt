package dev.kettle.gradle

import dev.kettle.gradle.support.KettleConsumerSampleProject
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * The cheap combined sanity probe: a single leg, `compileScala` only, no JVM execution yet -- proves
 * the built-in `scala` plugin and the real `dev.kettle.derived` transform work together in ONE project
 * before any richer acceptance test is built on top of an unverified combination.
 */
class ConsumerTransformSanityProbeTest {
    @Test
    fun `the scala plugin and the real dev-kettle-derived transform compile together in one project`(
        @TempDir projectDir: Path,
    ) {
        KettleConsumerSampleProject.write(projectDir)
        val result = GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments("compileScala", "kettleResolveCompileClasspath", "--stacktrace")
            .forwardOutput()
            .build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":compileScala")?.outcome, result.output)

        val resolved = KettleConsumerSampleProject.resolvedCompileClasspathDir(projectDir)
        val files = Files.list(resolved).use { it.toList() }
        val derivedJar = withClue(
            "expected exactly one *-kettle-derived.jar on the resolved compileClasspath, found: $files",
        ) {
            files.singleOrNull { it.fileName.toString().endsWith("-kettle-derived.jar") }.shouldNotBeNull()
        }

        val entries = ZipFile(derivedJar.toFile()).names
        withClue("derived jar has no .tasty entry -- ConsumerMain did not run for real. entries: $entries") {
            entries shouldExist { it.endsWith(".tasty") }
        }
        entries shouldExist { it == "kettle/dataenum/Money.class" }
    }
}
