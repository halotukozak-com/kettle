package dev.kettle.emitter

import dev.kettle.emitter.model.MinimalClassDef
import dev.kettle.emitter.stdlib.StdlibSymbols
import dev.kettle.emitter.support.JavaClassStub
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class MinimalClassRoundTripTest {
    companion object {
        private lateinit var emitter: TastyEmitter

        @JvmStatic
        @BeforeAll
        fun openEmitter() {
            emitter = TastyEmitter(StdlibSymbols.open(ScalaOracle.classpathEntries))
        }

        val BAR: MinimalClassDef = MinimalClassDef("kettle.emitted", "Bar")

        const val CONSUMER_FILE_NAME: String = "Consumer.scala"
        const val CONSUMER_OBJECT: String = "kettle.consumer.EmittedConsumer"
        const val CONSUMER_METHOD: String = "run"
        const val EXPECTED_RESULT: String = "ok:Bar"

        const val CONSUMER_SOURCE: String =
            "package kettle.consumer\n" +
                "\n" +
                "object EmittedConsumer {\n" +
                "  def run(): String = {\n" +
                "    val bar = new kettle.emitted.Bar\n" +
                "    \"ok:\" + bar.getClass.getSimpleName\n" +
                "  }\n" +
                "}\n"

        const val TYPE_ERROR_SOURCE: String =
            "package kettle.consumer.bad\n" +
                "\n" +
                "object WrongType {\n" +
                "  val wrong: Int = new kettle.emitted.Bar\n" +
                "}\n"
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
        val companionBytes =
            Files.readAllBytes(
                JavaClassStub.compile(BAR.packageName, BAR.simpleName, stubDir),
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

        val compiled =
            ScalaOracle.compile(
                sources = mapOf(CONSUMER_FILE_NAME to CONSUMER_SOURCE),
                outDir = tmp.resolve("consumer"),
                extraClasspath = listOf(dependency),
                options = listOf("-Werror"),
            )

        assertTrue(compiled.success, "scalac rejected Kettle-emitted TASTY:\n" + compiled.output)
        assertEquals(0, compiled.errorCount)
    }

    @Test
    fun `the compiled consumer executes and returns the expected runtime value`(
        @TempDir tmp: Path,
    ) {
        val dependency = emitDependency(tmp.resolve("dep"), tmp.resolve("stub"), BAR)
        val consumerOut = tmp.resolve("consumer")
        val compiled =
            ScalaOracle.compile(
                sources = mapOf(CONSUMER_FILE_NAME to CONSUMER_SOURCE),
                outDir = consumerOut,
                extraClasspath = listOf(dependency),
            )
        check(compiled.success) { "consumer compilation failed:\n" + compiled.output }

        val value =
            ScalaOracle.invokeObjectMethod(
                classpath = listOf(consumerOut, dependency),
                objectFqn = CONSUMER_OBJECT,
                methodName = CONSUMER_METHOD,
            )
        assertEquals(EXPECTED_RESULT, value)
    }

    @Test
    fun `the consumer resolves from TASTY, not from the companion class file`(
        @TempDir tmp: Path,
    ) {
        // Control leg: correct name -> compiles.
        val good = emitDependency(tmp.resolve("dep-good"), tmp.resolve("stub-good"), BAR)
        val control =
            ScalaOracle.compile(
                sources = mapOf(CONSUMER_FILE_NAME to CONSUMER_SOURCE),
                outDir = tmp.resolve("consumer-good"),
                extraClasspath = listOf(good),
            )
        assertTrue(control.success, "control leg must compile:\n" + control.output)

        // Discriminator leg: the .tasty declares Baz while the files are named Bar. The companion .class
        // is a genuine kettle.emitted.Bar, so if scalac were reading the class file this would still
        // compile. It must not.
        val mismatched =
            emitDependency(
                tmp.resolve("dep-bad"),
                tmp.resolve("stub-bad"),
                MinimalClassDef("kettle.emitted", "Baz"),
            )
        val result =
            ScalaOracle.compile(
                sources = mapOf(CONSUMER_FILE_NAME to CONSUMER_SOURCE),
                outDir = tmp.resolve("consumer-bad"),
                extraClasspath = listOf(mismatched),
            )

        assertFalse(
            result.success,
            "scalac ignored the emitted TASTY and fell back to the companion .class:\n" + result.output,
        )
        assertTrue(result.errorCount >= 1)
        assertTrue(
            result.output.contains("is not a member of"),
            "unexpected error text:\n" + result.output,
        )
    }

    @Test
    fun `a consumer that misuses the emitted type is rejected`(
        @TempDir tmp: Path,
    ) {
        val dependency = emitDependency(tmp.resolve("dep"), tmp.resolve("stub"), BAR)
        val result =
            ScalaOracle.compile(
                sources = mapOf("WrongType.scala" to TYPE_ERROR_SOURCE),
                outDir = tmp.resolve("consumer"),
                extraClasspath = listOf(dependency),
            )
        assertFalse(result.success, "a type error against the emitted API must be rejected:\n" + result.output)
        assertTrue(result.errorCount >= 1)
    }
}
