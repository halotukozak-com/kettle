package dev.kettle.gradle

import dev.kettle.consumer.support.KettleDoctorReport
import dev.kettle.gradle.support.KettleConsumerSampleProject
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * `gradle kettleDoctor` proven end-to-end on a real Scala 3 Gradle consumer: prints the shared report for
 * both classpaths without ever triggering [dev.kettle.gradle.consumer.KettleDerivedJarTransform], and
 * stays configuration-cache compatible.
 */
class KettleDoctorGradleTest {
    private val rowPattern = Regex(KettleDoctorReport.ROW_PATTERN)

    @Test
    fun `kettleDoctor prints a report for compile and runtime without deriving anything`(
        @TempDir projectDir: Path,
    ) {
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion")) {
            "kettle.kotlinVersion is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
        }
        KettleConsumerSampleProject.write(
            projectDir,
            extraImplementationCoordinates = listOf("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion"),
        )

        val result = GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments("kettleDoctor", "--stacktrace")
            .forwardOutput()
            .build()

        assertEquals(
            TaskOutcome.SUCCESS,
            result.task(":kettleDoctor")?.outcome,
            "kettleDoctor did not succeed\n" + result.output,
        )

        assertReportBlocks(result.output, kotlinVersion)
        assertNoDerivation(projectDir, result.output)
    }

    @Test
    fun `kettleDoctor prints the same rows under the configuration cache`(
        @TempDir projectDir: Path,
    ) {
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion")) {
            "kettle.kotlinVersion is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
        }
        KettleConsumerSampleProject.write(
            projectDir,
            extraImplementationCoordinates = listOf("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion"),
        )

        GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments("kettleDoctor", "--configuration-cache", "--stacktrace")
            .forwardOutput()
            .build()

        val second = GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments("kettleDoctor", "--configuration-cache", "--stacktrace")
            .forwardOutput()
            .build()

        assertEquals(
            TaskOutcome.SUCCESS,
            second.task(":kettleDoctor")?.outcome,
            "kettleDoctor did not succeed under the configuration cache\n" + second.output,
        )
        assertReportBlocks(second.output, kotlinVersion)
        assertNoDerivation(projectDir, second.output)
    }

    // --- shared assertions --------------------------------------------------------------------------

    private fun assertReportBlocks(output: String, kotlinVersion: String) {
        val rows = output.lines().filter { it.trimStart().startsWith(KettleDoctorReport.LINE_PREFIX + " |") }
        assertTrue(rows.isNotEmpty(), "expected at least one kettle-doctor row in output:\n$output")
        for (rawLine in rows) {
            val line = rawLine.substring(rawLine.indexOf(KettleDoctorReport.LINE_PREFIX))
            assertTrue(line.matches(rowPattern), "row did not match ROW_PATTERN, was: $line")
        }

        for (scope in listOf("compile", "runtime")) {
            val scopeRows = rows.map { it.substring(it.indexOf(KettleDoctorReport.LINE_PREFIX)) }
                .filter { it.contains("scope=$scope") }
            assertTrue(scopeRows.isNotEmpty(), "expected rows for scope=$scope in output:\n$output")

            val fixtureRow = scopeRows.single { it.contains(KettleConsumerSampleProject.FIXTURE_NAME) }
            assertTrue(
                fixtureRow.contains("WOULD_SUBSTITUTE") && fixtureRow.contains("cache=TOOL_MANAGED"),
                "expected the fixture jar row to be WOULD_SUBSTITUTE / cache=TOOL_MANAGED, was: $fixtureRow",
            )

            val stdlibRow = scopeRows.single { it.contains("kotlin-stdlib-$kotlinVersion.jar") }
            assertTrue(
                stdlibRow.contains("WOULD_SKIP_KOTLIN_RUNTIME") && stdlibRow.contains("cache=NOT_APPLICABLE"),
                "expected the kotlin-stdlib row to be WOULD_SKIP_KOTLIN_RUNTIME / cache=NOT_APPLICABLE, was: $stdlibRow",
            )
        }

        val headers = output.lines().filter { it.trim().startsWith(KettleDoctorReport.LINE_PREFIX + ":") }
        assertEquals(2, headers.size, "expected one header per scope, got:\n$output")
        assertTrue(headers.all { it.contains("tool=gradle") }, "expected tool=gradle in both headers, got: $headers")
    }

    private fun assertNoDerivation(projectDir: Path, output: String) {
        val buildDir = projectDir.resolve("build")
        val derivedJars = if (Files.isDirectory(buildDir)) {
            Files.walk(buildDir).use { stream ->
                stream.filter { it.fileName.toString().endsWith("-kettle-derived.jar") }.toList()
            }
        } else {
            emptyList()
        }
        assertTrue(derivedJars.isEmpty(), "expected no *-kettle-derived.jar anywhere, found: $derivedJars")
        assertFalse(
            output.contains("dev.kettle.consumer.ConsumerMain"),
            "kettleDoctor must never trigger the Kettle artifact transform / ConsumerMain, output:\n$output",
        )
    }
}
