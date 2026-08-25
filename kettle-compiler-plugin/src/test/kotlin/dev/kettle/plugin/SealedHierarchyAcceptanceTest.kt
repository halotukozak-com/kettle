package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * SEALED-01, proven the way ROADMAP.md words it: from REAL Kotlin source, through the real Kettle compiler
 * plugin, into TASTY a real Scala 3 compiler resolves, typechecks, and genuinely exhaustiveness-checks — not
 * from hand-built fixtures.
 *
 * 05-03's `SealedShapeAcceptanceTest` and 05-05's `NestedSealedExhaustivenessAcceptanceTest` already proved
 * the same TASTY shapes from hand-built `Scala3SourceUnit`s, exactly the pattern 03-VERIFICATION.md scored
 * insufficient on its own for a requirement whose wording says "generated TASTY represents Kotlin X". The
 * difference here is the input: a real `sealed interface` / `sealed class` compiled by a real kotlinc with
 * the real `KettlePluginRegistrar` attached.
 *
 * **What this class proves:** a real Kotlin `sealed interface` root, a real Kotlin `sealed class` root, a
 * real Kotlin `object` sealed subtype, and the refuse-to-seal safety rule for a nested subclass — all
 * through the real pipeline, against real scalac, on both matrix legs.
 *
 * **What this class does NOT prove:**
 *  - multi-file subclass discovery (SEALED-02) — see `MultiFileSealedHierarchyAcceptanceTest`
 *  - multi-level (nested-hierarchy) exhaustiveness (SEALED-03) — see `NestedSealedHierarchyAcceptanceTest`
 *  - runtime behaviour of any sealed subtype — out of this phase's scope (05-RESEARCH.md Pattern 4: scalac's
 *    exhaustiveness checking is driven purely by compile-time TASTY flags/annotations, no JVM-level marker)
 *
 * Task 3 of 05-06-PLAN.md is the only place SEALED-01 (together with SEALED-02/03) may be ticked in
 * `.planning/REQUIREMENTS.md`.
 */
class SealedHierarchyAcceptanceTest {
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

    /** For the pure-rejection legs: an error is expected, not a warning, so `-Werror` is not needed. */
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

    private fun shapeFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Shape.kt" to
                "package kettle.sample\n\n" +
                "sealed interface Shape\n" +
                "data class Circle(val radius: Double) : Shape\n" +
                "data class Square(val side: Double) : Shape\n",
        )

    private fun exprFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Expr.kt" to
                "package kettle.sample\n\n" +
                "sealed class Expr\n" +
                "data class Num(val value: Int) : Expr()\n" +
                "data class Neg(val inner: Int) : Expr()\n",
        )

    private fun resultFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Result.kt" to
                "package kettle.sample\n\n" +
                "sealed interface Result\n" +
                "object Loading : Result\n" +
                "data class Loaded(val value: Int) : Result\n",
        )

    private fun treeFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Tree.kt" to
                "package kettle.sample\n\n" +
                "sealed class Tree {\n" +
                "    data class Leaf(val value: Int) : Tree()\n" +
                "}\n",
        )

    @Test
    fun `a Kotlin sealed interface compiles without crashing the build and emits a tasty for the root and each subclass`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Shape.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Circle.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Square.tasty"), "files were: " + out.files)
    }

    @Test
    fun `a Scala 3 consumer sees a sealed trait, not an enum`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val ok =
            consumerResult(
                out,
                tmp,
                "package kettle.consumer\n\nobject C {\n" +
                    "  val s: kettle.sample.Shape = kettle.sample.Circle(1.0)\n}\n",
            )
        assertTrue(ok.success, "scalac rejected a sealed interface as a Shape value:\n" + ok.output)

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val shape = inspector.topLevelClass("kettle.sample.Shape")
        val declared = inspector.declaredNames(shape)
        listOf("values", "valueOf", "fromOrdinal").forEach {
            assertFalse(it in declared, "Shape must NOT carry Scala 3 enum scaffolding member $it: $declared")
        }
    }

    @Test
    fun `an exhaustive match over a Kotlin sealed interface compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val consumer =
            "package kettle.consumer\n\n" +
                "object C {\n" +
                "  def describe(s: kettle.sample.Shape): Int = s match {\n" +
                "    case c: kettle.sample.Circle => 0\n" +
                "    case sq: kettle.sample.Square => 1\n" +
                "  }\n" +
                "}\n"
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected an exhaustive match under -Werror:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings on an exhaustive match, got:\n" + ok.output)
    }

    @Test
    fun `a non-exhaustive match over a Kotlin sealed interface is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val consumer =
            "package kettle.consumer\n\n" +
                "object C {\n" +
                "  def describe(s: kettle.sample.Shape): Int = s match {\n" +
                "    case c: kettle.sample.Circle => 0\n" +
                "  }\n" +
                "}\n"
        val ok = consumerResult(out, tmp, consumer)
        // If this ever measures success == true, that is a REAL FINDING about the emitted @Child metadata
        // for a KOTLIN-derived sealed interface -- not something to weaken the assertion for.
        assertFalse(ok.success, "expected a non-exhaustive match to fail under -Werror:\n" + ok.output)
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    @Test
    fun `a Kotlin sealed class maps to a sealed abstract class and is exhaustiveness-checked`(
        @TempDir tmp: Path,
    ) {
        val out = exprFixture(tmp)

        val exhaustive =
            consumerResult(
                out,
                tmp,
                "package kettle.consumer\n\n" +
                    "object C {\n" +
                    "  def describe(e: kettle.sample.Expr): Int = e match {\n" +
                    "    case n: kettle.sample.Num => 0\n" +
                    "    case g: kettle.sample.Neg => 1\n" +
                    "  }\n" +
                    "}\n",
            )
        assertTrue(exhaustive.success, "scalac rejected an exhaustive match over Expr under -Werror:\n" + exhaustive.output)
        assertTrue(exhaustive.output.isBlank(), "expected zero warnings, got:\n" + exhaustive.output)

        val nonExhaustive =
            consumerResult(
                out,
                tmp,
                "package kettle.consumer2\n\n" +
                    "object C2 {\n" +
                    "  def describe(e: kettle.sample.Expr): Int = e match {\n" +
                    "    case n: kettle.sample.Num => 0\n" +
                    "  }\n" +
                    "}\n",
            )
        assertFalse(nonExhaustive.success, "expected a non-exhaustive match over Expr to fail under -Werror:\n" + nonExhaustive.output)
        assertTrue(
            nonExhaustive.output.contains("exhaustiv", ignoreCase = true) ||
                nonExhaustive.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + nonExhaustive.output,
        )

        // The observable consequence of the ABSTRACT flag: a sealed class root cannot be instantiated directly.
        val instantiate =
            consumerResultWithoutWerror(
                out,
                tmp,
                "package kettle.consumer.bad\n\nobject D {\n" +
                    "  val e = new kettle.sample.Expr()\n}\n",
            )
        assertFalse(instantiate.success, "expected instantiating the sealed abstract class Expr to fail:\n" + instantiate.output)
        assertTrue(instantiate.errorCount >= 1)
    }

    @Test
    fun `a Kotlin object subtype participates in exhaustiveness`(
        @TempDir tmp: Path,
    ) {
        val out = resultFixture(tmp)

        // This leg is TYPECHECKING only -- a Kotlin `object` compiles to a JVM class with an `INSTANCE`
        // field, not Scala's `MODULE$`, and giving object subtypes a runtime backing is explicitly out of
        // this phase's scope (SEALED-01/02/03 are compile-time requirements; 05-RESEARCH.md Pattern 4).
        val exhaustive =
            consumerResult(
                out,
                tmp,
                "package kettle.consumer\n\n" +
                    "object C {\n" +
                    "  def describe(r: kettle.sample.Result): Int = r match {\n" +
                    "    case kettle.sample.Loading => 0\n" +
                    "    case l: kettle.sample.Loaded => 1\n" +
                    "  }\n" +
                    "}\n",
            )
        assertTrue(exhaustive.success, "scalac rejected an exhaustive match including an object child:\n" + exhaustive.output)
        assertTrue(exhaustive.output.isBlank(), "expected zero warnings, got:\n" + exhaustive.output)

        val nonExhaustive =
            consumerResult(
                out,
                tmp,
                "package kettle.consumer2\n\n" +
                    "object C2 {\n" +
                    "  def describe(r: kettle.sample.Result): Int = r match {\n" +
                    "    case l: kettle.sample.Loaded => 1\n" +
                    "  }\n" +
                    "}\n",
            )
        assertFalse(nonExhaustive.success, "expected a non-exhaustive match omitting the object child to fail:\n" + nonExhaustive.output)
        assertTrue(
            nonExhaustive.output.contains("exhaustiv", ignoreCase = true) ||
                nonExhaustive.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + nonExhaustive.output,
        )
    }

    @Test
    fun `a hierarchy with a nested subclass is emitted OPEN with a diagnostic, never falsely sealed`(
        @TempDir tmp: Path,
    ) {
        val out = treeFixture(tmp)

        // The exact refuse-to-seal diagnostic text, per 05-04-SUMMARY.md:
        // "sealed class kettle.sample.Tree: its subclass(es) kettle.sample.Tree.Leaf are declared inside
        // another class body, which Kettle does not emit; it is emitted as an ordinary open type instead,
        // so Scala 3 exhaustiveness checking will not apply to it"
        assertTrue(
            out.kettleWarnings.any { it.contains("exhaustiveness") && it.contains("Leaf") },
            "expected a refuse-to-seal diagnostic naming Leaf and mentioning exhaustiveness, got: " + out.kettleWarnings,
        )

        // This is the test that proves Kettle failed SAFE rather than emitting a @Child pointing at a type
        // it never emitted: the root type really is open, so scalac demands a default case even when the
        // only known constructor pattern is covered.
        val consumer =
            "package kettle.consumer\n\n" +
                "object C {\n" +
                "  def describe(t: kettle.sample.Tree): Int = t match {\n" +
                "    case l: kettle.sample.Tree.Leaf => 0\n" +
                "  }\n" +
                "}\n"
        val ok = consumerResult(out, tmp, consumer)
        assertFalse(ok.success, "expected a match over the open Tree type to demand a default case:\n" + ok.output)
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                "package kettle.consumer.bad\n\nobject D {\n" +
                    "  val x: kettle.sample.NeverDeclaredShape = null\n}\n",
            )
        assertFalse(bad.success, "a type the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }
}
