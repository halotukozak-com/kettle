package dev.kettle.testkit.consumer

import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **Blocker A (CSPIKE-01(a)) — the single most load-bearing measurement of the entire v1.2 milestone.**
 *
 * Proves that a hand-built derived jar — the plain-kotlinc toy's own `.class` files patched with a
 * matching `TASTY` attribute, plus generated `.tasty`, plus runtime-backing classes — resolves in real
 * scalac and a `-Werror` Scala 3 consumer EXECUTES a concrete value against it.
 *
 * Must be run on BOTH Scala 3 matrix legs (3.3.8 and 3.8.4) INDEPENDENTLY. A per-leg divergence is a
 * reportable ADJUST-SCOPE finding for 19-04 to write into the verdict — never something to paper over or
 * work around here.
 */
class ConsumerJarProofTest {
    private fun derivedJar(tmp: Path) =
        DerivedJarAssembler.assemble(
            plainJar = ConsumerJarOracle.toyFixtureJar,
            module = ToyKModule.TOY_MODULE,
            workRoot = tmp,
            outJar = tmp.resolve("toy-derived.jar"),
        )

    @Test
    fun `a Scala 3 consumer compiles -Werror and executes against the derived jar`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.sample.Point
            import kettle.sample.Box
            object Consumer {
              def run(): Int = {
                val p = new Point(1, 2)
                val b = new Box[Int](40)
                p.x + p.sum() + b.value
              }
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("Consumer.scala" to src),
                    tmp.resolve("out"),
                    derived,
                    "kettle.consumer.Consumer",
                    "run",
                    44,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "Blocker A rung-3 proof FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(44, value, "expected 1 + 3 + 40 == 44 on Scala ${ScalaOracle.scalaVersion}")
    }

    @Test
    fun `runtime backing skipped nothing for the toy`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        assertTrue(derived.skipped.isEmpty(), "expected no runtime-backing skips, got: ${derived.skipped}")
    }

    @Test
    fun `the generated TASTY, not the Java shape, is what scalac resolved`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        // Against the erased Java shape (getValue(): Object), this would not typecheck at all -- a
        // genuine discriminator that the CONSUMER read real Scala 3 TASTY, not Java interop.
        val src =
            """
            package kettle.consumer
            import kettle.sample.Box
            object TastyShapeConsumer {
              def run(): Int = {
                val b: Box[Int] = new Box[Int](7)
                val v: Int = b.value
                v
              }
            }
            """.trimIndent()
        val value =
            ConsumerJarOracle.assertRoundTrips(
                mapOf("TastyShapeConsumer.scala" to src),
                tmp.resolve("out"),
                derived,
                "kettle.consumer.TastyShapeConsumer",
                "run",
                7,
            )
        assertEquals(7, value)
    }
}
