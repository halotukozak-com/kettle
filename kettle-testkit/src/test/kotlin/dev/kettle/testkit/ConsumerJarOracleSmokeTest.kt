package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Phase 19 / CSPIKE-01: proves [ConsumerJarOracle] works — a real Scala 3 consumer compiles `-Werror`
 * and EXECUTES against a jar on both matrix legs.
 *
 * This is also the **falsifiable "before" control for Blocker A**: the toy jar is passed as a
 * [DerivedJarResult] even though it carries NO `TASTY` attribute (it was built by plain kotlinc, never
 * touched by Kettle), so scalac must see only the Java-interop shape (`getX()` compiles, `.x` does not).
 * 19-02 flips the second assertion once a real derived jar exists.
 */
class ConsumerJarOracleSmokeTest {
    @Test
    fun `the harness compiles and executes a Scala 3 consumer against the plain toy jar`(
        @TempDir out: Path,
    ) {
        val derived = DerivedJarResult(ConsumerJarOracle.toyFixtureJar)
        val src =
            """
            package kettle.consumer
            import kettle.sample.Point
            object JavaShapeConsumer {
              def run(): Int = {
                val p = new Point(1, 2)
                p.getX() + p.sum()
              }
            }
            """.trimIndent()
        val value =
            ConsumerJarOracle.assertRoundTrips(
                mapOf("JavaShapeConsumer.scala" to src),
                out,
                derived,
                "kettle.consumer.JavaShapeConsumer",
                "run",
                4,
            )
        assertEquals(4, value)
    }

    @Test
    fun `without a TASTY attribute the Kotlin property is NOT visible as a Scala field`(
        @TempDir out: Path,
    ) {
        // The control 19-02 inverts: once the derived jar carries a real TASTY attribute, `p.x` resolves
        // as a native Scala 3 field access. Today, against the un-derived toy jar, it must fail to compile.
        val derived = DerivedJarResult(ConsumerJarOracle.toyFixtureJar)
        val src =
            """
            package kettle.consumer
            import kettle.sample.Point
            object FieldShapeConsumer {
              def run(): Int = {
                val p = new Point(1, 2)
                p.x
              }
            }
            """.trimIndent()
        val result = ConsumerJarOracle.compile(mapOf("FieldShapeConsumer.scala" to src), out, derived)
        assertFalse(result.success, "expected compile failure (no TASTY, no `.x` field), got success")
        assertTrue(result.output.contains("x"), "expected the compiler error to mention `x`:\n${result.output}")
    }

    @Test
    fun `the harness reports the running Scala version`() {
        val version = ScalaOracle.scalaVersion
        assertTrue(
            version == "3.3.8" || version == "3.9.0",
            "unexpected Scala version: $version (expected 3.3.8 or 3.9.0) — possible matrix-leg mix-up",
        )
    }
}
