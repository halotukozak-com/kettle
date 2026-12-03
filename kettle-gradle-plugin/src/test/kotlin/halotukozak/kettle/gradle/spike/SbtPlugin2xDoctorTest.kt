package halotukozak.kettle.gradle.spike

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The published `_sbt2_3` plugin loads under a real sbt 2.x, reports its substitution plan through
 * `kettleDoctor`, derives the Kotlin fixture jar from an empty cache and runs it on a forked JVM.
 */
@Tag("external-launcher")
class SbtPlugin2xDoctorTest {
    @Test
    @Timeout(value = 30, unit = TimeUnit.MINUTES)
    fun `the sbt 2_x plugin reports, derives and runs a Kotlin fixture jar`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)
        val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        val kotlinVersion = System.getProperty("kettle.kotlinVersion").shouldNotBeNull()

        val pluginRepo = SbtPluginFixture.publishOnceSbt2()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }
        val projectDir = Files.createDirectories(temp.resolve("sbt2-consumer"))
        SbtPluginFixture.writeDataEnumConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
            sbtVersion = SbtPluginFixture.SBT_2X,
        )
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val env = mapOf("KETTLE_CACHE_DIR" to temp.resolve("cache").toString())

        val doctor = ExternalLauncher
            .runSbt(projectDir, isolation, ["kettleDoctor"], timeoutMinutes = 25, extraEnv = env)
            .requireSuccess("sbt ${SbtPluginFixture.SBT_2X} kettleDoctor")
        for (scope in ["compile", "runtime"]) {
            withClue("[$scope] doctor output:\n${doctor.output}") {
                doctor.output shouldContain "kettle-doctor: tool=sbt scope=$scope"
                doctor.output shouldContain
                    "scope=$scope | kettle-dataenum-fixture-1.0.jar | WOULD_SUBSTITUTE | cache=MISS"
                doctor.output shouldContain
                    "scope=$scope | kotlin-stdlib-$kotlinVersion.jar | WOULD_SKIP_KOTLIN_RUNTIME"
            }
        }
        doctor.output shouldNotContain "Kettle: deriving"

        val run = ExternalLauncher
            .runSbt(
                projectDir,
                isolation,
                ["runMain kettle.consumer.transform.TransformMain"],
                timeoutMinutes = 25,
                extraEnv = env,
            ).requireSuccess("sbt ${SbtPluginFixture.SBT_2X} run")
        run.output shouldContain "Kettle: deriving"
        run.output shouldContain "KETTLE-SBT-RUN=8"
    }
}
