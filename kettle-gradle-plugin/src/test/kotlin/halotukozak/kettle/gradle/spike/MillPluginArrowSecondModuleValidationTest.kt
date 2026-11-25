package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.BuildToolOutcome
import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The Mill counterpart of [halotukozak.kettle.gradle.ArrowSecondModuleTransformAcceptanceTest]: a `KettleModule`
 * mixin, the real published `arrow-core` and `arrow-fx-coroutines` at the census release, and a forked JVM that
 * prints the exact string of the shared consumer. The outcome is recorded per module before a failure
 * propagates, and a launcher that cannot be bootstrapped is recorded as `launcher-missing`.
 */
class MillPluginArrowSecondModuleValidationTest {
    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `real published arrow-core and arrow-fx-coroutines compile and execute through the mill mixin`(
        @TempDir temp: Path,
    ) {
        val release = KettleConsumerSampleProject.arrowCensusRelease
        val artifacts = KettleConsumerSampleProject.ARROW_SECOND_MODULE_ARTIFACTS
        val launcher = runCatching { MillPluginFixture.millLauncher() }.getOrElse {
            BuildToolOutcome.launcherMissing(
                "mill",
                artifacts,
                release,
                launcherProperty = "mill-dist ${MillPluginFixture.MILL_VERSION}",
            )
        }

        BuildToolOutcome.record("mill", artifacts, release) {
            val publish = MillPluginFixture.publishOnce()
            val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
            val jvmCoordinates = KettleConsumerSampleProject.arrowSecondModuleJvmCoordinates()

            val projectDir = Files.createDirectories(temp.resolve("project"))
            MillPluginFixture.writeArrowConsumer(
                projectDir,
                publish.repo,
                publish.coordinate,
                glueRepo = null,
                scalaVersion = scalaVersion,
                arrowCoreCoordinate = jvmCoordinates.first(),
                additionalArrowCoordinates = jvmCoordinates.drop(1),
                consumerSource = KettleConsumerSampleProject.ARROW_SECOND_MODULE_SOURCE,
                consumerObject = KettleConsumerSampleProject.ARROW_SECOND_MODULE_OBJECT,
            )

            val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
            val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

            fun run(args: List<String>) = ExternalLauncher.runMill(
                projectDir = projectDir,
                isolation = isolation,
                args = args,
                extraFlags = ["--no-daemon"],
                timeoutMinutes = 35,
                launcher = launcher,
                extraEnv = extraEnv,
            )

            // Separate, sequential invocations sharing one isolation root, so a failure names its stage.
            run(["probe.compile"]).requireSuccess("mill probe.compile")
            val result = run(["probe.run"]).requireSuccess("mill probe.run")

            withClue({ "expected the shared second-module output in the run output:\n${result.output}" }) {
                result.output shouldContain
                    "KETTLE-MILL-ARROW=" + KettleConsumerSampleProject.ARROW_SECOND_MODULE_EXPECTED_RUN_OUTPUT
            }
        }
    }
}
