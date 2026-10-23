package dev.kettle.emitter

import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * **MEASUREMENT ONLY.**
 *
 * Records, by real JVM EXECUTION against the pinned real `scala3-compiler_3` in this repo, whether a bare
 * top-level Scala 3 `type` alias is definitionally transparent to `Mirror` derivation and to pattern
 * matching.
 *
 * A bare top-level `type` alias IS definitionally transparent. With `-Werror`, real scalac compiles
 * `summon[scala.deriving.Mirror.ProductOf[B]]` (where `type B = Box`) and `case Box(v)` matched against a
 * `val b: B`, and the compiled `AliasProbe.run` EXECUTES on a real JVM to the asserted `"7|9"` — the typer
 * sees straight through the alias to the real `Box` symbol, no extra machinery needed. Confirmed on both
 * matrix legs; re-proved end-to-end elsewhere through a Kettle-emitted alias.
 *
 * The companion TASTY-shape measurements (package-level monomorphic alias, function-type alias RHS) are
 * migrated to the folder-per-test TASTY-dump fixture `scala-package-level-typealias-in-package-module`
 * (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`).
 */
class TypeAliasGroundTruthTest {
    @Test
    fun `a bare top-level type alias is transparent to Mirror derivation and to pattern matching`() {
        val out = Files.createTempDirectory("kettle-typealias-transparency")
        val result = ScalaOracle.compile(
            mapOf(
                "Transparency.scala" to
                    //language=Scala
                    """
                    package kettle.ref

                    case class Box(x: Int)

                    type B = Box

                    object AliasProbe:
                      def run: String =
                        val m = summon[scala.deriving.Mirror.ProductOf[B]]
                        val built = m.fromProduct(Tuple1(9)).asInstanceOf[Box]
                        val b: B = Box(7)
                        val matched = b match { case Box(v) => v }
                        matched.toString + "|" + built.x.toString
                    """.trimIndent(),
            ),
            out,
            options = listOf("-Werror"),
        )
        assertTrue(
            result.success,
            "real scalac rejected Mirror/match through a top-level type alias — the phase's whole " +
                "\"cheap additive construct\" premise would be wrong. Compiler output:\n" + result.output,
        )
        val invoked = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.AliasProbe", "run")
        assertEquals(
            "7|9",
            invoked,
            "expected the alias to be transparent to both `match` and `Mirror`; got: $invoked",
        )
    }
}
