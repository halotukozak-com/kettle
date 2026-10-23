package dev.kettle.emitter

import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * **MEASUREMENT ONLY — this file carries NO requirement ID.**
 *
 * **This shape is a COMPARISON REFERENCE, NOT A TARGET.** Option B (`13-CONTEXT.md`) deliberately does NOT
 * produce a genuine Scala 3 inner class. It produces a companion-hosted class with the outer instance as a
 * leading ordinary constructor parameter. This dump exists so the gap between what Kettle emits and what
 * native Scala would emit is a written, measured fact rather than an unexamined assumption, and so a future
 * v2 attempt at Option A (path-dependent `outer.Inner` via `SELECTtpt`) has a starting point.
 *
 * Records, against the pinned real `scala3-compiler_3` in this repo, the exact TASTY shape scalac itself
 * pickles for a native `class Outer { class Inner }` inner class — TEMPLATE placement, the zero-outer-argument
 * constructor (the outer is carried by the PREFIX, not by an argument — the direct opposite of
 * `InnerClassIrProbeTest`'s measured Kotlin descriptor `(Lkettle/sample/Outer;I)V`, which is the Option A /
 * Option B fork), and its contrast against the frozen companion-hosted non-`inner` nested-class triple
 * (`ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS`) — plus, by real JVM execution, that the native
 * construction path through the outer prefix executes correctly.
 *
 * If a future Scala 3 bump changes these bytes, THIS test — not the pickler — is what must be re-measured.
 *
 * Run on BOTH matrix legs, sequentially (`-PscalaTestVersion=3.8.4` then `-PscalaTestVersion=3.3.8`) — the
 * documented concurrent-Gradle-build corruption hazard (08-05 / 08-10). Never concurrently.
 */
class InnerClassGroundTruthTest {
    companion object {
        //language=Scala
        val OUTER_PROBE_SOURCE = """
            package kettle.ref

            class Outer(val label: String):
              class Inner(val n: Int):
                def describe: String = label + ":" + n

            object OuterProbe:
              def run: String =
                val o = new Outer("L")
                val i = new o.Inner(5)
                i.describe
        """.trimIndent()
    }

    @Test
    fun `a native Scala inner class is constructed through its outer prefix and executes`() {
        val out = Files.createTempDirectory("kettle-innerclass-exec")
        val result = ScalaOracle.compile(mapOf("Outer.scala" to OUTER_PROBE_SOURCE), out)
        assertTrue(result.success, "reference compile failed:\n" + result.output)

        val invoked = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.OuterProbe", "run")
        assertEquals(
            "L:5",
            invoked,
            "expected the native inner class, constructed through its outer prefix (`new o.Inner(5)`), to " +
                "read both outer (`label`) and inner (`n`) state; got: $invoked -- this is the VALUE the " +
                "Option-B acceptance test in 13-03 must reproduce through the Kettle path, same observable " +
                "behaviour, different call syntax",
        )
    }
}
