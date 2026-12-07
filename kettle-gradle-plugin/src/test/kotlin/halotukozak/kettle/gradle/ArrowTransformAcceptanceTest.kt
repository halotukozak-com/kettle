package halotukozak.kettle.gradle

import halotukozak.kettle.consumer.support.testing.shouldCarryTastyAttribute
import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import halotukozak.kettle.gradle.support.ciMirrorArgs
import halotukozak.kettle.gradle.testing.shouldHaveSucceeded
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldBeADirectory
import io.kotest.matchers.paths.shouldBeAFile
import io.kotest.matchers.string.shouldContain
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * ONE full `com.halotukozak.kettle.consumer` Gradle end-to-end run of a real Scala 3 project applying
 * `com.halotukozak.kettle.consumer` + a NORMAL
 * `implementation("io.arrow-kt:arrow-core:2.2.3")` (a real Maven Central dependency, NOT a local fixture
 * jar) + the `arrowGlueFixture` glue library. `:compileScala` SUCCESS, real JVM execution of the Arrow
 * surface (`Either`/`Option`/`Ior` exhaustive matching through the derived glue, `Either.swap()`, and
 * `Either<out A, out B>` declaration-site variance), and a `TASTY` attribute on the substituted
 * `arrow-core-jvm` derived jar. (The `X.right()`/`X.left()` top-level extension-function surface is proven
 * headless by `ArrowConsumerProofTest` on both legs and is not re-exercised here: forcing the
 * `arrow.core` package facade to fully load surfaces a measured frozen-code Kotlin-function-typed-
 * parameter limitation on `EitherKt.flatMap` et al., which is out of scope to fix here.)
 *
 * The headless `ArrowConsumerProofTest` proof is the CORE evidence; this test proves the
 * real user-facing shape — one plugin + one `implementation(...)`. Depends on the Kotlin-runtime
 * denylist (without it the transform sends `kotlin-stdlib` to `ConsumerMain` and the build chokes — Pitfall
 * D).
 *
 * Run on BOTH Scala 3 matrix legs as two strictly-sequential invocations
 * (`-PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4`) — never concurrent (nested-`GradleRunner`
 * concurrent-build hazard, doubly so here: this build itself runs nested `javaexec` derivations).
 */
class ArrowTransformAcceptanceTest {
    companion {
        private const val CONSUMER_FQN = "kettle.consumer.arrow.ArrowTransformConsumer"

        private val ARROW_SIBLING_NAMES = ["arrow-annotations-jvm", "arrow-atomic-jvm", "arrow-exception-utils-jvm"]
    }

    @Test
    @Timeout(value = 12, unit = TimeUnit.MINUTES)
    fun `a real scala 3 gradle consumer of io_arrow-kt_arrow-core compiles, executes, and gets consumer-generated TASTY`(
        @TempDir projectDir: Path,
    ) {
        KettleConsumerSampleProject.writeArrow(projectDir)

        val result = GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments(*ciMirrorArgs, "compileScala", "kettleResolveRuntimeClasspath", "--stacktrace")
            .forwardOutput()
            .build()

        result shouldHaveSucceeded ":compileScala"
        // Arrow declares suspend functions and this project does not depend on kettle-runtime.
        result.output shouldContain "Add com.halotukozak:kettle-runtime:"

        val resolved = KettleConsumerSampleProject.resolvedRuntimeClasspathDir(projectDir)
        val files = Files.list(resolved).use { it.sorted().toList() }
        val names = files.map { it.fileName.toString() }
        println("[ArrowTransformAcceptanceTest] resolved runtimeClasspath (${names.size}): $names")

        // The real published arrow-core resolves to arrow-core-jvm; the transform must have substituted it
        // with a consumer-derived jar carrying TASTY.
        val derivedArrowCore = withClue(
            { "no arrow-core-jvm*-kettle-derived.jar on the resolved runtimeClasspath: $names" },
        ) {
            files
                .singleOrNull {
                    it.fileName.toString().startsWith("arrow-core-jvm") &&
                        it.fileName.toString().endsWith("-kettle-derived.jar")
                }.shouldNotBeNull()
        }

        val eitherClassBytes = withClue({ "no arrow/core/Either.class in $derivedArrowCore" }) {
            ZipFile(derivedArrowCore.toFile()).getBytes("arrow/core/Either.class").shouldNotBeNull()
        }
        eitherClassBytes.shouldCarryTastyAttribute()

        // The glue library the consumer imports (com.example.arrowglue.*) must also be TASTY-carrying.
        val derivedGlue = withClue(
            {
                "no ${KettleConsumerSampleProject.ARROW_GLUE_NAME}*-kettle-derived.jar on the resolved runtimeClasspath: $names"
            },
        ) {
            files
                .singleOrNull {
                    it.fileName.toString().startsWith(KettleConsumerSampleProject.ARROW_GLUE_NAME) &&
                        it.fileName.toString().endsWith("-kettle-derived.jar")
                }.shouldNotBeNull()
        }

        // The Arrow sibling jars may be derived OR pass through — either is acceptable, the build is
        // green either way. Record which happened below.
        val siblingOutcome = ARROW_SIBLING_NAMES.associateWith { sibling ->
            when {
                names.any { it.startsWith(sibling) && it.endsWith("-kettle-derived.jar") } -> "derived"
                names.any { it.startsWith(sibling) } -> "passed-through"
                else -> "absent"
            }
        }
        println("[ArrowTransformAcceptanceTest] Arrow sibling-jar derive-vs-passthrough outcome: $siblingOutcome")

        // kotlin-stdlib MUST have passed through unchanged (Task 1's denylist) — never derived.
        withClue("kotlin-stdlib was derived — the Kotlin-runtime-jar denylist (24-03 Task 1) did not fire: $names") {
            names.filter { it.startsWith("kotlin-stdlib") && it.endsWith("-kettle-derived.jar") }.shouldBeEmpty()
        }
        names shouldExist { it.startsWith("kotlin-stdlib") }

        val scalaClassesDir = KettleConsumerSampleProject.scalaClassesDir(projectDir)
        scalaClassesDir.shouldBeADirectory()

        // The execute half: a real JVM runs the compiled Scala program against the full resolved
        // (transformed) runtimeClasspath — the derived arrow-core-jvm + derived glue + the (passed-through
        // or derived) siblings + kotlin-stdlib.
        val executed = ScalaOracle.invokeObjectMethod([scalaClassesDir] + files, CONSUMER_FQN, "run")
        println(
            "[ArrowTransformAcceptanceTest] executed ArrowTransformConsumer.run() on Scala ${ScalaOracle.scalaVersion} => $executed",
        )
        withClue(
            "a real JVM executed the compiled Scala Arrow consumer against the transform-derived " +
                "runtimeClasspath but did not return the expected Either/Option/Ior/variance/extension " +
                "surface output on Scala ${ScalaOracle.scalaVersion}",
        ) {
            executed shouldEqual KettleConsumerSampleProject.ARROW_EXPECTED_RUN_OUTPUT
        }

        // touch derivedGlue so the unused-var lint stays quiet and the assertion above is load-bearing
        derivedGlue.shouldBeAFile()
    }
}
