package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.model.MinimalClassDef
import halotukozak.kettle.emitter.support.JavaClassStub
import halotukozak.kettle.emitter.support.openEmitter
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.emitter.testing.shouldNotCompile
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class MinimalClassRoundTripTest {
    companion {
        private val emitter: TastyEmitter = openEmitter()

        internal val BAR: MinimalClassDef = MinimalClassDef(NES("kettle.emitted"), NES("Bar"))

        const val CONSUMER_FILE_NAME: String = "Consumer.scala"
        const val CONSUMER_OBJECT: String = "kettle.consumer.EmittedConsumer"
        const val CONSUMER_METHOD: String = "run"
        const val EXPECTED_RESULT: String = "ok:Bar"

        //language=Scala
        val CONSUMER_SOURCE: String = """
            package kettle.consumer

            object EmittedConsumer {
              def run(): String = {
                val bar = new kettle.emitted.Bar
                "ok:" + bar.getClass.getSimpleName
              }
            }

        """.trimIndent()

        //language=Scala
        val TYPE_ERROR_SOURCE: String = """
            package kettle.consumer.bad

            object WrongType {
              val wrong: Int = new kettle.emitted.Bar
            }

        """.trimIndent()
    }

    /**
     * Emits [declared] into [outDir] but names the files after [BAR], so the TASTY's own class name and
     * the file name agree only when [declared] IS [BAR]. The companion .class is always a real
     * `kettle.emitted.Bar`, so anything that resolves must have come from the .tasty.
     */
    private fun emitDependency(
        outDir: Path,
        stubDir: Path,
        declared: MinimalClassDef,
    ): Path {
        val companionBytes = Files.readAllBytes(
            JavaClassStub.compile(BAR.packageName.toString(), BAR.simpleName.toString(), stubDir),
        )
        emitter.writeTo(declared, outDir, companionBytes)
        if (declared != BAR) {
            // Rename the emitted pair onto Bar's paths: the TASTY still declares `declared.simpleName`.
            Files.move(
                outDir.resolve(declared.tastyPath),
                outDir.resolve(BAR.tastyPath),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            )
            Files.move(
                outDir.resolve(declared.classPath),
                outDir.resolve(BAR.classPath),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            )
        }
        return outDir
    }

    @Test
    fun `a real Scala 3 compiler accepts emitted TASTY as a classpath dependency`(
        @TempDir tmp: Path,
    ) {
        val dependency = emitDependency(tmp.resolve("dep"), tmp.resolve("stub"), BAR)

        val compiled = ScalaOracle.compile(
            sources = mapOf(CONSUMER_FILE_NAME to CONSUMER_SOURCE),
            outDir = tmp.resolve("consumer"),
            extraClasspath = [dependency],
            options = ["-Werror"],
        )

        compiled.shouldCompile()
        compiled.errorCount shouldEqual 0
    }

    @Test
    fun `the compiled consumer executes and returns the expected runtime value`(
        @TempDir tmp: Path,
    ) {
        val dependency = emitDependency(tmp.resolve("dep"), tmp.resolve("stub"), BAR)
        val consumerOut = tmp.resolve("consumer")
        val compiled = ScalaOracle.compile(
            sources = mapOf(CONSUMER_FILE_NAME to CONSUMER_SOURCE),
            outDir = consumerOut,
            extraClasspath = [dependency],
        )
        withClue("consumer compilation failed:\n" + compiled.output) {
            compiled.success.shouldBeTrue()
        }

        val value = ScalaOracle.invokeObjectMethod(
            classpath = [consumerOut, dependency],
            objectFqn = CONSUMER_OBJECT,
            methodName = CONSUMER_METHOD,
        )
        value shouldEqual EXPECTED_RESULT
    }

    @Test
    fun `the consumer resolves from TASTY, not from the companion class file`(
        @TempDir tmp: Path,
    ) {
        // Control leg: correct name -> compiles.
        val good = emitDependency(tmp.resolve("dep-good"), tmp.resolve("stub-good"), BAR)
        val control = ScalaOracle.compile(
            sources = mapOf(CONSUMER_FILE_NAME to CONSUMER_SOURCE),
            outDir = tmp.resolve("consumer-good"),
            extraClasspath = [good],
        )
        control.shouldCompile()

        // Discriminator leg: the .tasty declares Baz while the files are named Bar. The companion .class
        // is a genuine kettle.emitted.Bar, so if scalac were reading the class file this would still
        // compile. It must not.
        val mismatched = emitDependency(
            tmp.resolve("dep-bad"),
            tmp.resolve("stub-bad"),
            MinimalClassDef(NES("kettle.emitted"), NES("Baz")),
        )
        val result = ScalaOracle.compile(
            sources = mapOf(CONSUMER_FILE_NAME to CONSUMER_SOURCE),
            outDir = tmp.resolve("consumer-bad"),
            extraClasspath = [mismatched],
        )

        withClue("scalac ignored the emitted TASTY and fell back to the companion .class:\n" + result.output) {
            result.shouldNotCompile()
        }
        result.errorCount shouldBeGreaterThanOrEqualTo 1
        result.output shouldContain "is not a member of"
    }

    @Test
    fun `a consumer that misuses the emitted type is rejected`(
        @TempDir tmp: Path,
    ) {
        val dependency = emitDependency(tmp.resolve("dep"), tmp.resolve("stub"), BAR)
        val result = ScalaOracle.compile(
            sources = mapOf("WrongType.scala" to TYPE_ERROR_SOURCE),
            outDir = tmp.resolve("consumer"),
            extraClasspath = [dependency],
        )
        result.shouldNotCompile()
        result.errorCount shouldBeGreaterThanOrEqualTo 1
    }
}
