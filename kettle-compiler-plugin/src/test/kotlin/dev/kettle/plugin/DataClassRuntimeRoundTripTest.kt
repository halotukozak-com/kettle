package dev.kettle.plugin

import dev.kettle.plugin.DataClassRuntimeRoundTripTest.Companion.CONSUMER_SOURCE
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.RuntimeContract
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * The third and final rung of DATA-01's evidence: a real Scala 3 consumer of a Kettle-emitted case class,
 * compiled by REAL `scalac` (not merely typechecked, per `DataClassAcceptanceTest`; not merely reflectively
 * probed against a hand-built stub, per `DataClassRuntimeBackingTest`) EXECUTES on a real JVM and every
 * operation it performs returns the correct value.
 *
 * `RuntimeContract.CONSUMER_SOURCE` (04-09) stays untouched and owned by
 * [RuntimeContractGroundTruthTest] -- it was built for reference-scanning, concatenating every value into
 * one opaque interpolated string. This file compiles a NEW, assertion-friendly consumer whose result is
 * `;`-joined and `key=value`-shaped, so each operation's result can be checked independently.
 */
class DataClassRuntimeRoundTripTest {
    companion object {
        private const val CONSUMER_FQN = "kettle.consumer.roundtrip.Consumer"

        //language=Scala
        private val CONSUMER_SOURCE =
            """
            package kettle.consumer.roundtrip
            import kettle.sample.*

            object Consumer:
              def run: String =
                val p = Point(1, 2)
                val r = p.copy(3, 4)
                val eq = p == Point(1, 2)
                val a = p.x + p.y
                val arity = p.productArity
                val pe = p.productElement(0)
                val d = p match { case Point(x, y) => x + y }
                val mp = summon[scala.deriving.Mirror.ProductOf[Point]]
                val fp = mp.fromProduct(Tuple2(7, 8)).asInstanceOf[Point]
                List("r=" + r.x + "," + r.y, "eq=" + eq, "a=" + a, "arity=" + arity, "pe=" + pe,
                     "d=" + d, "fp=" + fp.x + "," + fp.y).mkString(";")
            """.trimIndent()

        /** Compiles [RuntimeContract.POINT_SOURCE] through the real Kettle pipeline, then compiles and
         * executes [CONSUMER_SOURCE] against it with real scalac. Returns the raw `run` output string. */
        private fun compileAndRun(tmp: Path): Pair<Path, String> {
            val out = KettleEmittedClasspath.from(tmp, RuntimeContract.POINT_SOURCE)
            val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
            val compiled =
                ScalaOracle.compile(
                    mapOf("Consumer.scala" to CONSUMER_SOURCE),
                    consumerOut,
                    extraClasspath = listOf(out.classesDir),
                )
            assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

            val result =
                ScalaOracle.invokeObjectMethod(listOf(consumerOut, out.classesDir), CONSUMER_FQN, "run") as String
            return out.classesDir to result
        }

        private fun parseFields(output: String): Map<String, String> =
            output.split(";").associate { field ->
                val (key, value) = field.split("=", limit = 2)
                key to value
            }
    }

    @Test
    fun `a real Scala 3 consumer of a Kettle-emitted case class compiles and executes correctly`(
        @TempDir tmp: Path,
    ) {
        val (_, output) = compileAndRun(tmp)
        assertTrue(output.isNotBlank(), "expected a non-blank result string")

        val fields = parseFields(output)
        assertEquals("3,4", fields["r"], "p.copy(3, 4) should produce Point(3, 4); output=$output")
        assertEquals("true", fields["eq"], "p == Point(1, 2) should be true; output=$output")
        assertEquals("3", fields["a"], "p.x + p.y should be 1 + 2 = 3; output=$output")
        assertEquals("2", fields["arity"], "productArity should be 2; output=$output")
        assertEquals("1", fields["pe"], "productElement(0) should be x == 1; output=$output")
        assertEquals("3", fields["d"], "pattern-matched x + y should be 1 + 2 = 3; output=$output")
        assertEquals(
            "7,8",
            fields["fp"],
            "Mirror.fromProduct(Tuple2(7, 8)) should construct Point(7, 8); output=$output",
        )
    }

    @Test
    fun `the round trip is deterministic across fresh temp dirs`(
        @TempDir tmp1: Path,
        @TempDir tmp2: Path,
    ) {
        val (classesDir1, output1) = compileAndRun(tmp1)
        val (classesDir2, output2) = compileAndRun(tmp2)

        assertEquals(output1, output2, "the executed result string must be identical across independent runs")

        val consumerClass1 = tmp1.resolve("consumer").resolve("kettle/consumer/roundtrip/Consumer\$.class")
        val consumerClass2 = tmp2.resolve("consumer").resolve("kettle/consumer/roundtrip/Consumer\$.class")
        assertArrayEquals(
            Files.readAllBytes(consumerClass1),
            Files.readAllBytes(consumerClass2),
            "the compiled consumer's .class bytes must be byte-identical across independent runs",
        )
        // Sanity: both runs really did compile against a real, non-empty Kettle-emitted classesDir.
        assertTrue(Files.exists(classesDir1.resolve("kettle/sample/Point\$.class")))
        assertTrue(Files.exists(classesDir2.resolve("kettle/sample/Point\$.class")))
    }

    @Test
    fun `RuntimeContract missingFrom is empty for the Point-owned contract after this round trip`(
        @TempDir tmp: Path,
    ) {
        val (classesDir, _) = compileAndRun(tmp)

        val missing =
            RuntimeContract.missingFrom(classesDir).filter { it.ownerInternalName.startsWith("kettle/sample/Point") }

        assertTrue(missing.isEmpty(), "Point-owned members still missing after real-scalac execution: $missing")
    }
}
