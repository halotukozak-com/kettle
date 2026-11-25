package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.BuildToolOutcome
import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The sbt counterpart of [halotukozak.kettle.gradle.ArrowSecondModuleTransformAcceptanceTest]: one
 * `addSbtPlugin(...)` line, the real published `arrow-core` and `arrow-fx-coroutines` at the census release, and
 * a forked JVM that prints the exact string of the shared consumer. The outcome is recorded per module before a
 * failure propagates, and an absent launcher is recorded as `launcher-missing`.
 */
@Tag("external-launcher")
class SbtPluginArrowSecondModuleValidationTest {
    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `real published arrow-core and arrow-fx-coroutines compile and execute through the sbt plugin`(
        @TempDir temp: Path,
    ) {
        val release = KettleConsumerSampleProject.arrowCensusRelease
        val artifacts = KettleConsumerSampleProject.ARROW_SECOND_MODULE_ARTIFACTS
        val launcherProperty = ExternalLauncher.SBT_LAUNCHER_PROPERTY
        if (ExternalLauncher.launcherOrNull(launcherProperty) == null) {
            BuildToolOutcome.launcherMissing("sbt", artifacts, release, launcherProperty = launcherProperty)
        }

        BuildToolOutcome.record("sbt", artifacts, release) {
            val pluginRepo = SbtPluginFixture.publishOnce()
            val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
            val jvmCoordinates = KettleConsumerSampleProject.arrowSecondModuleJvmCoordinates()

            val projectDir = Files.createDirectories(temp.resolve("project"))
            SbtPluginFixture.writeArrowConsumer(
                projectDir,
                pluginRepo,
                glueRepo = null,
                scalaVersion = scalaVersion,
                arrowCoreCoordinate = jvmCoordinates.first(),
                additionalArrowCoordinates = jvmCoordinates.drop(1),
                consumerSource = KettleConsumerSampleProject.ARROW_SECOND_MODULE_SOURCE,
                consumerObject = KettleConsumerSampleProject.ARROW_SECOND_MODULE_OBJECT,
            )

            val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
            val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

            // Separate, sequential invocations sharing one isolation root, so a failure names its stage.
            ExternalLauncher
                .runSbt(projectDir, isolation, ["compile"], timeoutMinutes = 35, extraEnv = extraEnv)
                .requireSuccess("sbt compile")
            val run = ExternalLauncher
                .runSbt(projectDir, isolation, ["run"], timeoutMinutes = 35, extraEnv = extraEnv)
                .requireSuccess("sbt run")

            withClue({ "expected the shared second-module output in the run output:\n${run.output}" }) {
                run.output shouldContain
                    "KETTLE-SBT-ARROW=" + KettleConsumerSampleProject.ARROW_SECOND_MODULE_EXPECTED_RUN_OUTPUT
            }
        }
    }
}
