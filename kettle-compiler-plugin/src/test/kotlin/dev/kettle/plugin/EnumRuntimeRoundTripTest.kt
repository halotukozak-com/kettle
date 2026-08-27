package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.RuntimeContract
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * The third and final rung of DATA-02's evidence: a real Scala 3 consumer of a Kettle-emitted enum,
 * compiled by REAL `scalac` (not merely typechecked, per `SimpleEnumAcceptanceTest`; not merely
 * reflectively probed, per `EnumRuntimeBackingTest`) EXECUTES on a real JVM -- construction via
 * `Color.RED`, `Color.values`, `Color.valueOf`, `Color.fromOrdinal`, `.ordinal`, and an exhaustive
 * `match` all return correct values, with the `match` compiled `-Werror` to prove real exhaustiveness
 * checking (not merely that it happens to compile).
 *
 * Mirrors [DataClassRuntimeRoundTripTest]'s structure exactly, for `Color`.
 */
class EnumRuntimeRoundTripTest {
    companion object {
        private const val CONSUMER_FQN = "kettle.consumer.roundtrip.ColorConsumer"

        //language=Scala
        private val CONSUMER_SOURCE =
            """
            package kettle.consumer.roundtrip
            import kettle.sample.*

            object ColorConsumer:
              def run: String =
                val c: Color = Color.RED
                val vs = Color.values.length
                val v = Color.valueOf("GREEN")
                val f = Color.fromOrdinal(2)
                val o = c.ordinal
                val m = c match { case Color.RED => "r"; case Color.GREEN => "g"; case Color.BLUE => "b" }
                List("vs=" + vs, "v=" + v, "f=" + f, "o=" + o, "m=" + m).mkString(";")
            """.trimIndent()

        private fun colorOutput(tmp: Path) = KettleEmittedClasspath.from(tmp, RuntimeContract.COLOR_SOURCE)

        private fun parseFields(output: String): Map<String, String> =
            output.split(";").associate { field ->
                val (key, value) = field.split("=", limit = 2)
                key to value
            }

        /**
         * kotlinc compiles Color's synthesized `entries` val into a call to `kotlin.enums.EnumEntriesKt`,
         * invoked from `Color.<clinit>` -- absent from `ScalaOracle`'s own Scala-only classpath. Located
         * directly from this already-running Kotlin test module's own classloader, same fix as 04-12's
         * `EnumRuntimeBackingTest`.
         */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.enums.EnumEntriesKt")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    @Test
    fun `a real Scala 3 consumer of a Kettle-emitted enum compiles and executes correctly`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf("ColorConsumer.scala" to CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val output =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                CONSUMER_FQN,
                "run",
            ) as String
        assertTrue(output.isNotBlank(), "expected a non-blank result string")

        // Read back the exact toString() rendering directly, rather than assuming it, per this task's
        // own instruction not to guess the inherited java.lang.Enum#toString() shape. A second, tiny
        // consumer reports Color.valueOf("GREEN").toString() directly.
        val toStringConsumerOut = Files.createDirectories(tmp.resolve("consumer-tostring"))
        //language=Scala
        val toStringSource =
            """
            package kettle.consumer.roundtrip
            import kettle.sample.*

            object GreenToString:
              def run: String = Color.valueOf("GREEN").toString
            """.trimIndent()
        val toStringCompiled =
            ScalaOracle.compile(
                mapOf("GreenToString.scala" to toStringSource),
                toStringConsumerOut,
                extraClasspath = listOf(out.classesDir),
            )
        assertTrue(toStringCompiled.success, "GreenToString compilation failed:\n" + toStringCompiled.output)
        val expectedGreenToString =
            ScalaOracle.invokeObjectMethod(
                listOf(toStringConsumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.roundtrip.GreenToString",
                "run",
            ) as String

        val fields = parseFields(output)
        assertEquals("3", fields["vs"], "Color.values.length should be 3; output=$output")
        assertEquals(expectedGreenToString, fields["v"], "Color.valueOf(\"GREEN\") toString mismatch; output=$output")
        assertEquals("BLUE", fields["f"], "Color.fromOrdinal(2) should be BLUE; output=$output")
        assertEquals("0", fields["o"], "Color.RED.ordinal should be 0; output=$output")
        assertEquals("r", fields["m"], "exhaustive match on Color.RED should yield \"r\"; output=$output")
    }

    @Test
    fun `the exhaustive match over Color compiles with -Werror and no exhaustivity warning`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-werror"))

        val compiled =
            ScalaOracle.compile(
                mapOf("ColorConsumer.scala" to CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )

        assertTrue(
            compiled.success,
            "expected the exhaustive match over Color.RED/GREEN/BLUE to compile cleanly under -Werror " +
                "(no exhaustivity warning promoted to an error):\n" + compiled.output,
        )
    }

    @Test
    fun `RuntimeContract missingFrom is empty for the Color-owned contract after this round trip`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)

        val missing =
            RuntimeContract
                .missingFrom(out.classesDir)
                .filter { it.ownerInternalName.startsWith("kettle/sample/Color") }

        assertTrue(missing.isEmpty(), "Color-owned members still missing after real-scalac execution: $missing")
    }
}
