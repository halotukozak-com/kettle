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
            "Point.kt" to
                //language=kotlin
                """
                package kettle.sample

                data class Point(val x: Int, val y: Int)
                """.trimIndent(),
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
        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val p = kettle.sample.Point(1, 2)
              val a: Int = p.x
              val b: Int = p.y
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected constructing/reading the emitted data class:\n" + ok.output)
    }

    @Test
    fun `every synthesized case-class member is callable`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val p = kettle.sample.Point(1, 2)
              val q = kettle.sample.Point(3, 4)
              val a: kettle.sample.Point = p.copy(3, 4)
              val b: Boolean = p == q
              val c: Int = p.hashCode()
              val d: String = p.toString()
              val e: Boolean = p.canEqual(q)
              val f: Int = p.productArity
              val g: String = p.productPrefix
              val h: Any = p.productElement(0)
              val i: String = p.productElementName(0)
              val j: Int = p._1
              val k: Int = p._2
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected a consumer calling every synthesized member:\n" + ok.output)
    }

    @Test
    fun `the Mirror Product surface resolves`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val m = summon[scala.deriving.Mirror.Of[kettle.sample.Point]]
            }
            """.trimIndent()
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
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  val p = kettle.sample.Point(1, 2)
                  val a: Int = p.component1()
                }
                """.trimIndent(),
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
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  val p = kettle.sample.Point(1, 2)
                  val a = p.neverDeclared()
                }
                """.trimIndent(),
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
                "Named.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    interface Tagged
                    data class Named(val n: String) : Tagged
                    """.trimIndent(),
            )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val named = kettle.sample.Named("hi")
              val tagged: kettle.sample.Tagged = named
              val n: String = named.n
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected a data class with a String field and interface parent:\n" + ok.output)
    }
}
