package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * SEALED-03, proven the way ROADMAP.md words it: a real Kotlin multi-level sealed hierarchy remains
 * exhaustiveness-checkable on the Scala 3 side at EVERY level, not just the root — from real Kotlin source,
 * through the real Kettle compiler plugin, into TASTY a real scalac resolves and exhaustiveness-checks.
 *
 * 05-05's `NestedSealedExhaustivenessAcceptanceTest` already proved this same descent from hand-built
 * `Scala3SourceUnit`s. This class mirrors those assertions with genuine Kotlin source spread across
 * separate files, proving the mapper (05-04) applies `SealedHierarchySynthesis` uniformly to a root and to
 * an intermediate sealed node with no root-detection logic anywhere, driven by real Kotlin IR.
 *
 * **What this class does NOT prove:** multi-file discovery completeness at a single level — see
 * `MultiFileSealedHierarchyAcceptanceTest`. Root-shape/refuse-to-seal coverage lives in
 * `SealedHierarchyAcceptanceTest`.
 */
class NestedSealedHierarchyAcceptanceTest {
    private fun consumerResult(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult =
        ScalaOracle.compile(
            mapOf("C.scala" to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
            options = listOf("-Werror"),
        )

    private fun consumerResultWithoutWerror(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult =
        ScalaOracle.compile(
            mapOf("D.scala" to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
        )

    //language=kotlin
    private val nestedKt =
        """
        package kettle.sample

        sealed interface Nested
        """.trimIndent()

    //language=kotlin
    private val nestedChildKt =
        """
        package kettle.sample

        sealed interface NestedChild : Nested
        """.trimIndent()

    //language=kotlin
    private val leafAKt =
        """
        package kettle.sample

        data class LeafA(val a: Int) : NestedChild
        """.trimIndent()

    //language=kotlin
    private val leafBKt =
        """
        package kettle.sample

        data class LeafB(val b: Int) : NestedChild
        """.trimIndent()

    //language=kotlin
    private val otherChildKt =
        """
        package kettle.sample

        data class OtherChild(val y: Int) : Nested
        """.trimIndent()

    private fun nestedFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Nested.kt" to nestedKt,
            "NestedChild.kt" to nestedChildKt,
            "LeafA.kt" to leafAKt,
            "LeafB.kt" to leafBKt,
            "OtherChild.kt" to otherChildKt,
        )

    @Test
    fun `a root match covering only the intermediate node is exhaustive`(
        @TempDir tmp: Path,
    ) {
        val out = nestedFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        val ok =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer

                object C {
                  def describe(n: kettle.sample.Nested): Int = n match {
                    case c: kettle.sample.NestedChild => 0
                    case o: kettle.sample.OtherChild => 1
                  }
                }
                """.trimIndent(),
            )
        assertTrue(ok.success, "scalac rejected a root match covering only the intermediate node:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
    }

    @Test
    fun `a root match expanded into the intermediate node's own leaves is exhaustive`(
        @TempDir tmp: Path,
    ) {
        val out = nestedFixture(tmp)
        // This only passes if NestedChild's own @Child list was emitted and read -- the intermediate node
        // is sealed in its own right, two levels up from the root. This is the load-bearing proof of the
        // whole class: nothing in Nested's own annotations mentions LeafA/LeafB.
        val ok =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer2

                object C2 {
                  def describe(n: kettle.sample.Nested): Int = n match {
                    case a: kettle.sample.LeafA => 0
                    case b: kettle.sample.LeafB => 1
                    case o: kettle.sample.OtherChild => 2
                  }
                }
                """.trimIndent(),
            )
        assertTrue(ok.success, "scalac rejected a root match expanded into the intermediate node's own leaves:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
    }

    @Test
    fun `a root match expanded but missing one leaf is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val out = nestedFixture(tmp)
        val bad =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer3

                object C3 {
                  def describe(n: kettle.sample.Nested): Int = n match {
                    case a: kettle.sample.LeafA => 0
                    case o: kettle.sample.OtherChild => 2
                  }
                }
                """.trimIndent(),
            )
        assertFalse(bad.success, "expected a root match missing LeafB to fail under -Werror:\n" + bad.output)
        assertTrue(
            bad.output.contains("exhaustiv", ignoreCase = true) || bad.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + bad.output,
        )
    }

    @Test
    fun `a match over the intermediate node itself is exhaustiveness-checked`(
        @TempDir tmp: Path,
    ) {
        val out = nestedFixture(tmp)
        val ok =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer4

                object C4 {
                  def describe(c: kettle.sample.NestedChild): Int = c match {
                    case a: kettle.sample.LeafA => 0
                    case b: kettle.sample.LeafB => 1
                  }
                }
                """.trimIndent(),
            )
        assertTrue(ok.success, "scalac rejected an exhaustive match typed directly over NestedChild:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)

        val bad =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer5

                object C5 {
                  def describe(c: kettle.sample.NestedChild): Int = c match {
                    case a: kettle.sample.LeafA => 0
                  }
                }
                """.trimIndent(),
            )
        assertFalse(bad.success, "expected a non-exhaustive match over NestedChild (missing LeafB) to fail:\n" + bad.output)
        assertTrue(
            bad.output.contains("exhaustiv", ignoreCase = true) || bad.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + bad.output,
        )
    }

    @Test
    fun `the intermediate node does not claim its parent's other children`(
        @TempDir tmp: Path,
    ) {
        val out = nestedFixture(tmp)
        // A match over NestedChild covering exactly its own two leaves is already clean (proven above).
        // Adding OtherChild -- which belongs to Nested, not NestedChild -- must not silently typecheck as a
        // reachable case. Measured behaviour (both matrix legs): scalac accepts the match (OtherChild is not
        // a *syntax* error) but flags the OtherChild case as [E030] Match case Unreachable -- a plain
        // (non-`-Werror`) compile succeeds with that warning, so `-Werror` is what turns it into a hard
        // failure, exactly the same idiom used for non-exhaustiveness elsewhere in this class.
        val rejected =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer6

                object C6 {
                  def describe(c: kettle.sample.NestedChild): Int = c match {
                    case a: kettle.sample.LeafA => 0
                    case b: kettle.sample.LeafB => 1
                    case o: kettle.sample.OtherChild => 2
                  }
                }
                """.trimIndent(),
            )
        assertFalse(
            rejected.success,
            "expected scalac (-Werror) to reject an unreachable OtherChild case under a NestedChild scrutinee:\n" +
                rejected.output,
        )
        assertTrue(
            rejected.output.contains("nreachable", ignoreCase = true) ||
                rejected.output.contains("not a member", ignoreCase = true),
            "expected the diagnostic to mention unreachability or type mismatch:\n" + rejected.output,
        )
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val out = nestedFixture(tmp)
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  val x: kettle.sample.NeverDeclaredLeaf = null
                }
                """.trimIndent(),
            )
        assertFalse(bad.success, "a type the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }
}
