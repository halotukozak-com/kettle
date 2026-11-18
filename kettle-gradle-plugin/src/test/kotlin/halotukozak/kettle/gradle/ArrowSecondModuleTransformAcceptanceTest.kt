package halotukozak.kettle.gradle

import halotukozak.kettle.consumer.support.testing.shouldCarryTastyAttribute
import halotukozak.kettle.gradle.support.BuildToolOutcome
import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import halotukozak.kettle.gradle.support.ciMirrorArgs
import halotukozak.kettle.gradle.testing.shouldHaveSucceeded
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.equals.shouldEqual
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * A real Scala 3 Gradle consumer applying `com.halotukozak.kettle.consumer` with two plain Arrow dependencies,
 * `arrow-core` and `arrow-fx-coroutines`, at the census release. Both are resolved from Maven Central, both
 * arrive derived with TASTY on the runtime classpath, and the compiled program runs on a real JVM: it matches
 * on `Either.swap()` from `arrow-core` and instantiates the `ExitCase` subclasses from `arrow-fx-coroutines`,
 * both members the census shows as emitted.
 *
 * The outcome is recorded per module by [BuildToolOutcome] before a failure propagates.
 */
class ArrowSecondModuleTransformAcceptanceTest {
    private val derivedModules = mapOf(
        "arrow-core-jvm" to "arrow/core/Either.class",
        "arrow-fx-coroutines-jvm" to "arrow/fx/coroutines/ExitCase.class",
    )

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a gradle consumer of arrow-core and arrow-fx-coroutines compiles and runs on derived jars`(
        @TempDir projectDir: Path,
    ) {
        val release = KettleConsumerSampleProject.arrowCensusRelease

        BuildToolOutcome.record("gradle", KettleConsumerSampleProject.ARROW_SECOND_MODULE_ARTIFACTS, release) {
            KettleConsumerSampleProject.writeArrow(
                projectDir,
                arrowCoordinates = KettleConsumerSampleProject.arrowSecondModuleCoordinates(),
                withGlue = false,
                consumerSource = KettleConsumerSampleProject.ARROW_SECOND_MODULE_SOURCE,
                consumerFileName = "${KettleConsumerSampleProject.ARROW_SECOND_MODULE_OBJECT}.scala",
            )

            val result = GradleRunner
                .create()
                .withProjectDir(projectDir.toFile())
                .withArguments(*ciMirrorArgs, "compileScala", "kettleResolveRuntimeClasspath", "--stacktrace")
                .forwardOutput()
                .build()
            result shouldHaveSucceeded ":compileScala"

            val files = Files.list(KettleConsumerSampleProject.resolvedRuntimeClasspathDir(projectDir)).use {
                it.sorted().toList()
            }
            val names = files.map { it.fileName.toString() }
            println("[ArrowSecondModuleTransformAcceptanceTest] resolved runtimeClasspath (${names.size}): $names")

            for ([artifact, marker] in derivedModules) {
                val derived = withClue({ "no $artifact*-kettle-derived.jar on the runtimeClasspath: $names" }) {
                    files
                        .singleOrNull {
                            it.fileName.toString().startsWith(artifact) &&
                                it.fileName.toString().endsWith("-kettle-derived.jar")
                        }.shouldNotBeNull()
                }
                ZipFile(derived.toFile()).getBytes(marker).shouldNotBeNull().shouldCarryTastyAttribute()
            }

            val executed = ScalaOracle.invokeObjectMethod(
                [KettleConsumerSampleProject.scalaClassesDir(projectDir)] + files,
                "kettle.consumer.arrow.${KettleConsumerSampleProject.ARROW_SECOND_MODULE_OBJECT}",
                "run",
            )
            withClue("the derived arrow-core and arrow-fx-coroutines surface did not produce the expected output") {
                executed shouldEqual KettleConsumerSampleProject.ARROW_SECOND_MODULE_EXPECTED_RUN_OUTPUT
            }
        }
    }
}
