package halotukozak.kettle.gradle

import halotukozak.kettle.consumer.support.KettleDoctorReport
import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import halotukozak.kettle.gradle.support.ciMirrorArgs
import halotukozak.kettle.gradle.testing.shouldHaveSucceeded
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * `gradle kettleDoctor` proven end-to-end on a real Scala 3 Gradle consumer: prints the shared report for
 * both classpaths without ever triggering [halotukozak.kettle.gradle.consumer.KettleDerivedJarTransform], and
 * stays configuration-cache compatible.
 */
class KettleDoctorGradleTest {
    private val rowPattern = Regex(KettleDoctorReport.ROW_PATTERN)

    @Test
    fun `kettleDoctor prints a report for compile and runtime without deriving anything`(
        @TempDir projectDir: Path,
    ) {
        val kotlinVersion = withClue(
            "kettle.kotlinVersion is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        }
        KettleConsumerSampleProject.write(
            projectDir,
            extraImplementationCoordinates = ["org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion"],
        )

        val result = GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments(*ciMirrorArgs, "kettleDoctor", "--stacktrace")
            .forwardOutput()
            .build()

        result shouldHaveSucceeded ":kettleDoctor"

        assertReportBlocks(result.output, kotlinVersion)
        assertNoDerivation(projectDir, result.output)
    }

    @Test
    fun `kettleDoctor prints the same rows under the configuration cache`(
        @TempDir projectDir: Path,
    ) {
        val kotlinVersion = withClue(
            "kettle.kotlinVersion is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        }
        KettleConsumerSampleProject.write(
            projectDir,
            extraImplementationCoordinates = ["org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion"],
        )

        GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments(*ciMirrorArgs, "kettleDoctor", "--configuration-cache", "--stacktrace")
            .forwardOutput()
            .build()

        val second = GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments(*ciMirrorArgs, "kettleDoctor", "--configuration-cache", "--stacktrace")
            .forwardOutput()
            .build()

        second shouldHaveSucceeded ":kettleDoctor"
        assertReportBlocks(second.output, kotlinVersion)
        assertNoDerivation(projectDir, second.output)
    }

    // --- shared assertions --------------------------------------------------------------------------

    private fun assertReportBlocks(output: String, kotlinVersion: String) {
        val rows = output.lines().filter { it.trimStart().startsWith(KettleDoctorReport.LINE_PREFIX + " |") }
        withClue("expected at least one kettle-doctor row in output:\n$output") {
            rows.shouldNotBeEmpty()
        }
        rows.map { it.substring(it.indexOf(KettleDoctorReport.LINE_PREFIX)) }.forAll { it shouldMatch rowPattern }

        for (scope in ["compile", "runtime"]) {
            val scopeRows = rows
                .map { it.substring(it.indexOf(KettleDoctorReport.LINE_PREFIX)) }
                .filter { "scope=$scope" in it }
            withClue("expected rows for scope=$scope in output:\n$output") {
                scopeRows.shouldNotBeEmpty()
            }

            val fixtureRow = scopeRows.single { KettleConsumerSampleProject.FIXTURE_NAME in it }
            withClue("expected the fixture jar row to be WOULD_SUBSTITUTE / cache=TOOL_MANAGED, was: $fixtureRow") {
                fixtureRow shouldContain "WOULD_SUBSTITUTE"
                fixtureRow shouldContain "cache=TOOL_MANAGED"
            }

            val stdlibRow = scopeRows.single { "kotlin-stdlib-$kotlinVersion.jar" in it }
            withClue(
                "expected the kotlin-stdlib row to be WOULD_SKIP_KOTLIN_RUNTIME / cache=NOT_APPLICABLE, was: $stdlibRow",
            ) {
                stdlibRow shouldContain "WOULD_SKIP_KOTLIN_RUNTIME"
                stdlibRow shouldContain "cache=NOT_APPLICABLE"
            }
        }

        val headers = output.lines().filter { it.trim().startsWith(KettleDoctorReport.LINE_PREFIX + ":") }
        withClue("expected one header per scope, got:\n$output") { headers shouldHaveSize 2 }
        headers.filter { "tool=gradle" !in it }.shouldBeEmpty()
    }

    private fun assertNoDerivation(projectDir: Path, output: String) {
        val buildDir = projectDir.resolve("build")
        val derivedJars = if (Files.isDirectory(buildDir)) {
            Files.walk(buildDir).use { stream ->
                stream.filter { it.fileName.toString().endsWith("-kettle-derived.jar") }.toList()
            }
        } else {
            []
        }
        derivedJars.shouldBeEmpty()
        output shouldNotContain "halotukozak.kettle.consumer.ConsumerMain"
    }
}
