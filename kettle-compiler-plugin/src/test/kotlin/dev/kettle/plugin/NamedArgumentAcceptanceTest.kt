package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * FIDELITY-01 (`.planning/FEATURE-PARITY.md`), the NAMED-arguments half only: verification-first probe (the
 * MIRROR-01 precedent) into whether Scala 3's named-argument calling convention already works against
 * Kettle-emitted TASTY with ZERO new Kettle code, since Scala's `f(y = 2, x = 1)` syntax is purely a
 * caller-side mechanism that reads the callee's real parameter names out of TASTY -- and Kettle already emits
 * real Kotlin parameter names (every other acceptance test's `def f(x: Int, y: Int)`-shaped signatures are
 * only callable positionally at all because the names are already right).
 *
 * Does NOT touch the other half of FIDELITY-01 (default parameter VALUES, `fun f(x: Int, y: Int = 2)`) --
 * that needs real bytecode for a `$default$N` accessor evaluating an arbitrary Kotlin expression, a
 * materially different and larger problem, tracked separately.
 */
class NamedArgumentAcceptanceTest {
    private companion object {
        //language=kotlin
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            fun describe(width: Int, height: Int): String = "w=" + width + ",h=" + height

            class Box(val width: Int, val height: Int) {
                fun area(): Int = width * height
                fun resize(newWidth: Int, newHeight: Int): Box = Box(newWidth, newHeight)
            }

            data class Point(val x: Int, val y: Int)
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Named.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir),
            "kettle.consumer.named.$name",
            "run",
        )
    }

    @Test
    fun `a top-level function is callable with named arguments, out of source order`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "TopLevelNamed",
                //language=Scala
                """
                package kettle.consumer.named
                import kettle.sample.describe

                object TopLevelNamed:
                  def run: String = describe(height = 3, width = 7)
                """.trimIndent(),
            )
        assertEquals("w=7,h=3", result, "expected describe(height=3, width=7) = \"w=7,h=3\"; got: $result")
    }

    @Test
    fun `an instance method is callable with named arguments, out of source order`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "MemberNamed",
                //language=Scala
                """
                package kettle.consumer.named
                import kettle.sample.Box

                object MemberNamed:
                  def run: Int =
                    val b = new Box(2, 3)
                    val resized = b.resize(newHeight = 10, newWidth = 5)
                    resized.area()
                """.trimIndent(),
            )
        assertEquals(50, result, "expected resize(newHeight=10, newWidth=5).area() = 5*10 = 50; got: $result")
    }

    @Test
    fun `a case-class constructor is callable with named arguments, out of source order`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "CtorNamed",
                //language=Scala
                """
                package kettle.consumer.named
                import kettle.sample.Point

                object CtorNamed:
                  def run: String =
                    val p = Point(y = 9, x = 4)
                    p.x.toString + "," + p.y.toString
                """.trimIndent(),
            )
        assertEquals("4,9", result, "expected Point(y=9, x=4) => x=4,y=9; got: $result")
    }

    @Test
    fun `a mix of named and positional arguments works`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "MixedNamed",
                //language=Scala
                """
                package kettle.consumer.named
                import kettle.sample.describe

                object MixedNamed:
                  def run: String = describe(7, height = 3)
                """.trimIndent(),
            )
        assertEquals("w=7,h=3", result, "expected describe(7, height=3) = \"w=7,h=3\"; got: $result")
    }
}
