package dev.kettle.emitter

import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * Real scalac's native TASTY for class-level F-bounded type parameters, both matrix legs: the
 * argument-position shape (`Sorter[T <: Comparable[T]]`) and the CRTP head-position shape
 * (`Builder[T <: Builder[T]]`). Every self-reference is an address-based TYPEREFsymbol; Kettle's
 * pickler must match these shapes.
 *
 * The primary-constructor ctor-copy ground truth this file used to pin is now the folder-per-test
 * TASTY-dump fixtures `scala-fbound-sorter-ctor-typeparam-copy` and `scala-fbound-builder-ctor-typeparam-copy`
 * (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`).
 */
class FBoundGroundTruthTest {
    // ---- Real scalac's native class-level f-bound: argument position (Sorter[T <: Comparable[T]]) -----

    @Test
    fun `real scalac accepts and executes the native class-level f-bound -- both legs`() {
        val out = Files.createTempDirectory("kettle-fbound-exec")
        val result = ScalaOracle.compile(mapOf("SorterProbe.scala" to EXEC_PROBE_SOURCE), out)
        assertTrue(result.success, "real scalac rejected a native class-level f-bound + consumer:\n" + result.output)
        val value = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.SorterProbe", "run")
        assertEquals(
            5,
            value,
            "MEASURED: `new Sorter[Num](Num(9)).pick(Num(4))` == 9 - 4 == 5. This is the value the Kettle " +
                "path must reproduce for this shape; got: $value",
        )
    }

    // ---- Real scalac's native class-level f-bound: CRTP head position (Builder[T <: Builder[T]]) ------

    @Test
    fun `real scalac accepts and executes the native CRTP f-bound -- both legs`() {
        val out = Files.createTempDirectory("kettle-crtp-exec")
        val result = ScalaOracle.compile(mapOf("BuilderProbe.scala" to BUILDER_EXEC_PROBE_SOURCE), out)
        assertTrue(result.success, "real scalac rejected a native CRTP class-level f-bound + consumer:\n" + result.output)
        val value = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.BuilderProbe", "run")
        assertEquals(
            5,
            value,
            "MEASURED: `new Builder[Counter](2).total(new Counter(3))` == 2 + 3 == 5. This is the value the " +
                "Kettle path must reproduce for this shape; got: $value",
        )
    }

    internal companion object {
        //language=Scala
        const val EXEC_PROBE_SOURCE = "package kettle.ref\n\n" +
            "class Sorter[T <: Comparable[T]](val value: T):\n" +
            "  def pick(other: T): Int = value.compareTo(other)\n\n" +
            "final class Num(val n: Int) extends Comparable[Num]:\n" +
            "  def compareTo(o: Num): Int = n - o.n\n\n" +
            "object SorterProbe:\n" +
            "  def run: Int = new Sorter[Num](new Num(9)).pick(new Num(4))\n"

        //language=Scala
        const val BUILDER_EXEC_PROBE_SOURCE = "package kettle.ref\n\n" +
            "class Builder[T <: Builder[T]](val count: Int):\n" +
            "  def total(other: T): Int = count + other.count\n\n" +
            "final class Counter(n: Int) extends Builder[Counter](n)\n\n" +
            "object BuilderProbe:\n" +
            "  def run: Int = new Builder[Counter](2).total(new Counter(3))\n"

        /** Real scalac's native class-level `TYPEPARAM T` preorder tag sequence for
         *  `class Sorter[T <: Comparable[T]]`, used externally by `ClassLevelFBoundShapeAcceptanceTest`. */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 163, 117, 64, 161, 117, 64, 116, 90, 116, 64, 6, 22)

        /** Definition-node targets inside Sorter's class-level `TYPEPARAM T`, used externally by
         *  `ClassLevelFBoundShapeAcceptanceTest`. */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_SORTER_SYMBOL_REF_TARGETS: List<String> = listOf("TYPEPARAM T", "TYPEDEF Sorter")
    }
}
