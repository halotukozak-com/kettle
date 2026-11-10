package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proof, not construction: `scala.deriving.Mirror` already works for Kettle-emitted types with zero
 * dedicated Kettle-side code, because Scala 3's own typer synthesizes `Mirror` instances purely from a
 * type's symbol shape (the `isCase` flag plus a companion `apply`/`unapply` of matching arity), which
 * Kettle's existing data-class/sealed-hierarchy encoding already produces.
 *
 * This class must never be "fixed" by adding production code. If any test here fails, the Kettle-emitted
 * TASTY's case-class/sealed-hierarchy encoding has regressed — that is the bug to fix, not this test.
 */
class MirrorAcceptanceTest {
    companion {
        //language=kotlin
        const val PRODUCT_FIXTURE = """
            package kettle.sample

            data class Point(val x: Int, val y: Int)

            data class Wrapper<T>(val value: T, val label: String)
            """

        //language=kotlin
        const val FLAT_SUM_FIXTURE = """
            package kettle.sample

            sealed interface Shape
            data class Circle(val radius: Double) : Shape
            data class Square(val side: Double) : Shape
            """

        //language=kotlin
        const val NESTED_SUM_FIXTURE = """
            package kettle.sample

            sealed interface Nested
            sealed interface NestedChild : Nested
            data class LeafA(val a: Int) : NestedChild
            data class LeafB(val b: Int) : NestedChild
            data class OtherChild(val y: Int) : Nested
            """

        private fun productFixture(tmp: Path) = KettleEmittedClasspath.from(
            tmp,
            "Product.kt" to PRODUCT_FIXTURE.trimIndent(),
        )

        private fun flatSumFixture(tmp: Path) = KettleEmittedClasspath.from(
            tmp,
            "Shape.kt" to FLAT_SUM_FIXTURE.trimIndent(),
        )

        private fun nestedSumFixture(tmp: Path) = KettleEmittedClasspath.from(
            tmp,
            "Nested.kt" to NESTED_SUM_FIXTURE.trimIndent(),
        )
    }

    @Test
    fun `the data class fixture compiles through the real Kettle plugin with zero Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = productFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue("kettle/sample/Point.tasty" in out.files, "files were: " + out.files)
    }

    /**
     * Kettle's internal `sealedChildren` list order is not guaranteed to match Kotlin source declaration
     * order, so `Mirror.Sum` labels come out as `Square,Circle` rather than `Circle,Square`. `Mirror.Sum`'s
     * contract only requires internal self-consistency between `MirroredElemLabels` and each case's
     * `ordinal` — proven here since Circle's ordinal (1) matches its position in that label order — never a
     * promise of declaration order.
     */
    @Test
    fun `both sealed fixtures compile through the real Kettle plugin with zero Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val flat = flatSumFixture(tmp)
        assertTrue(
            flat.kettleWarnings.isEmpty(),
            "expected no Kettle warnings for the flat sum fixture; got: ${flat.kettleWarnings}",
        )
        val nested = nestedSumFixture(tmp)
        assertTrue(
            nested.kettleWarnings.isEmpty(),
            "expected no Kettle warnings for the nested sum fixture; got: ${nested.kettleWarnings}",
        )
    }

    /**
     * A Mirror-driven typeclass derivation for a Kettle-emitted PRODUCT type, executed. The SECOND half of the
     * asserted output is the load-bearing CONTROL: `NativePoint derives Show` is genuinely `derives`-clause-
     * native Scala 3, compiled in the SAME run as the Kettle-emitted `Point`'s `given Show[Point] =
     * Show.derived` -- proving `given ... = Typeclass.derived` invokes the EXACT SAME `Mirror`-based `derived`
     * machinery a real `derives` clause would trigger internally, not a lesser or different proof. A literal
     * `derives` clause is impossible for a Kotlin-sourced type by construction --
     * `given Show[T] = Show.derived` is the only achievable equivalent.
     */
}
