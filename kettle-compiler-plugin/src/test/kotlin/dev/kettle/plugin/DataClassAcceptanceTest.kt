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
 * DATA-01, proven the way ROADMAP.md words it: from REAL Kotlin source, through the real Kettle compiler
 * plugin, into TASTY a real Scala 3 compiler resolves and typechecks — not from hand-built fixtures.
 *
 * 04-04's `CaseClassShapeAcceptanceTest` proved the same case-class shape from a hand-built
 * `Scala3SourceUnit`, exactly the pattern 03-VERIFICATION.md scored insufficient on its own for TYPE-04/05
 * in Phase 3. The difference here is the input: a real `data class` compiled by a real kotlinc with the
 * real `KettlePluginRegistrar` attached.
 *
 * **What this test proves:** DATA-01's TASTY-representation half — real Kotlin source, through the real
 * plugin, into TASTY a real scalac resolves and typechecks as a genuine Scala 3 case class, including the
 * `Mirror.Product` surface.
 *
 * **What this test does NOT prove:** runtime behaviour. `Point.apply(1, 2)`, `Point.unapply(p)`, `p._1` and
 * `p.productArity` all TYPECHECK here but would throw `NoSuchMethodError` if actually EXECUTED, because
 * Kettle authors `Point$.class` as an empty carrier and Kotlin's own bytecode has none of the Scala
 * protocol members. 04-09 is the plan that gives the companion a real runtime backing and makes these calls
 * actually runnable.
 *
 * DATA-01 therefore stays `[ ]` Pending in REQUIREMENTS.md after this plan.
 */
class DataClassAcceptanceTest {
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

    private fun pointFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Point.kt" to "package kettle.sample\n\ndata class Point(val x: Int, val y: Int)\n",
        )

    @Test
    fun `a Kotlin data class emits a tasty beside the class with no diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Point.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Point.class"), "files were: " + out.files)
        assertTrue(out.files.contains($$"kettle/sample/Point$.class"), "files were: " + out.files)
    }

    @Test
    fun `a Scala 3 consumer constructs the data class and reads its fields`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val consumer =
            "package kettle.consumer\n\nobject C {\n" +
                "  val p = kettle.sample.Point(1, 2)\n" +
                "  val a: Int = p.x\n" +
                "  val b: Int = p.y\n}\n"
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected constructing/reading the emitted data class:\n" + ok.output)
    }

    @Test
    fun `every synthesized case-class member is callable`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val consumer =
            "package kettle.consumer\n\nobject C {\n" +
                "  val p = kettle.sample.Point(1, 2)\n" +
                "  val q = kettle.sample.Point(3, 4)\n" +
                "  val a: kettle.sample.Point = p.copy(3, 4)\n" +
                "  val b: Boolean = p == q\n" +
                "  val c: Int = p.hashCode()\n" +
                "  val d: String = p.toString()\n" +
                "  val e: Boolean = p.canEqual(q)\n" +
                "  val f: Int = p.productArity\n" +
                "  val g: String = p.productPrefix\n" +
                "  val h: Any = p.productElement(0)\n" +
                "  val i: String = p.productElementName(0)\n" +
                "  val j: Int = p._1\n" +
                "  val k: Int = p._2\n}\n"
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected a consumer calling every synthesized member:\n" + ok.output)
    }

    @Test
    fun `the Mirror Product surface resolves`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val consumer =
            "package kettle.consumer\n\nobject C {\n" +
                "  val m = summon[scala.deriving.Mirror.Of[kettle.sample.Point]]\n}\n"
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac could not summon Mirror.Of[Point]:\n" + ok.output)
    }

    @Test
    fun `Kotlin's own synthetic members are NOT exposed`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                "package kettle.consumer.bad\n\nobject D {\n" +
                    "  val p = kettle.sample.Point(1, 2)\n" +
                    "  val a: Int = p.component1()\n}\n",
            )
        assertFalse(
            bad.success,
            "Kotlin's own component1 must not resolve through the emitted TASTY view:\n" + bad.output,
        )
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `the TASTY is really read`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                "package kettle.consumer.bad\n\nobject D {\n" +
                    "  val p = kettle.sample.Point(1, 2)\n" +
                    "  val a = p.neverDeclared()\n}\n",
            )
        assertFalse(bad.success, "a member the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `tasty-query sees the case-class protocol surface`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)

        val cls = inspector.topLevelClass("kettle.sample.Point")
        val parents = inspector.parentNames(cls)
        assertTrue(parents.any { it.contains("Product") }, "parents were: $parents")
        assertTrue(parents.any { it.contains("Serializable") }, "parents were: $parents")

        val declared = inspector.declaredNames(cls)
        listOf("copy", "canEqual", "productArity", "productElement", "productElementName", "_1", "_2").forEach {
            assertTrue(it in declared, "missing declared member $it, declared were: $declared")
        }

        val module = inspector.moduleClass("kettle.sample.Point")
        val moduleDeclared = inspector.declaredNames(module)
        listOf("apply", "unapply", "fromProduct", "MirroredMonoType").forEach {
            assertTrue(it in moduleDeclared, "missing companion member $it, declared were: $moduleDeclared")
        }
    }

    @Test
    fun `a data class with a String field and a Kotlin interface parent works`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Named.kt" to (
                    "package kettle.sample\n\n" +
                        "interface Tagged\n" +
                        "data class Named(val n: String) : Tagged\n"
                ),
            )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        val consumer =
            "package kettle.consumer\n\nobject C {\n" +
                "  val named = kettle.sample.Named(\"hi\")\n" +
                "  val tagged: kettle.sample.Tagged = named\n" +
                "  val n: String = named.n\n}\n"
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected a data class with a String field and interface parent:\n" + ok.output)
    }
}
