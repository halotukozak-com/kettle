package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves DATA-01's TASTY shape through a real Scala 3 compiler over a hand-built `Scala3SourceUnit`:
 * `Scala3TreePickler`'s new case-class output (04-04 Tasks 1/2) is not merely byte-shaped correctly — it
 * round-trips through scalac, is really read (not silently ignored), and a Scala 3 consumer can call and
 * destructure it. Mirrors [ObjectShapeAcceptanceTest]'s structure and `ScalaOracle`/`TastyInspector` usage.
 *
 * This does NOT close DATA-01: that needs real Kotlin source driving the mapper and pickler (04-07) and a
 * runtime backing for the companion (04-09) — see this plan's own objective and 03-VERIFICATION.md, which
 * scored `ObjectShapeAcceptanceTest`'s hand-built-fixture pattern as insufficient on its own for closing a
 * requirement.
 *
 * **Typechecking only** — read that literally. At this point in the phase the emitted `Point$.class` is an
 * empty carrier with no `MODULE$` and no method bodies — `Point.apply(1, 2)` / `Point.unapply(p)` would
 * throw `NoSuchMethodError` if actually EXECUTED. Every test below proves scalac accepts and typechecks
 * the consumer source against the emitted TASTY; none of them execute the emitted class. 04-09 is the plan
 * that gives the companion a real runtime backing and makes these calls actually runnable.
 */
class CaseClassShapeAcceptanceTest {
    @Test
    fun `a pickled case class is accepted by real scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        val ok =
            ScalaOracle.compile(
                mapOf(
                    "C.scala" to
                        //language=Scala
                        """
                        package kettle.consumer

                        object C {
                          val p: kettle.emitted.Point = kettle.emitted.Point(1, 2)
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected the emitted case class:\n" + ok.output)
    }

    @Test
    fun `the consumer can call every synthesized member`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val p: kettle.emitted.Point = kettle.emitted.Point(1, 2)
              val q: kettle.emitted.Point = kettle.emitted.Point(3, 4)
              val a: Int = p.x
              val b: Int = p.y
              val c: kettle.emitted.Point = p.copy(3, 4)
              val d: Boolean = p == q
              val e: Int = p.hashCode()
              val f: String = p.toString()
              val g: Boolean = p.canEqual(q)
              val h: Int = p.productArity
              val i: String = p.productPrefix
              val j: Any = p.productElement(0)
              val k: Int = p._1
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected a consumer calling every synthesized member:\n" + ok.output)
    }

    @Test
    fun `the consumer can destructure the case class`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val p: kettle.emitted.Point = kettle.emitted.Point(1, 2)
              val kettle.emitted.Point(a, b) = p: @unchecked
              val sum: Int = p match {
                case kettle.emitted.Point(x, y) => x + y
              }
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out3"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected destructuring the emitted case class:\n" + ok.output)
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        val bad =
            ScalaOracle.compile(
                mapOf(
                    "D.scala" to
                        //language=Scala
                        """
                        package kettle.consumer.bad

                        object D {
                          val p: kettle.emitted.Point = kettle.emitted.Point(1, 2)
                          val x = p.neverDeclared()
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out4"),
                extraClasspath = listOf(dep),
            )
        assertFalse(bad.success, "a member the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `tasty-query sees the case-class protocol surface`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass("kettle.emitted.Point")

        val parents = inspector.parentNames(cls)
        assertTrue(parents.any { it.contains("Product") }, "parents were: $parents")
        assertTrue(parents.any { it.contains("Serializable") }, "parents were: $parents")

        val declared = inspector.declaredNames(cls)
        listOf(
            "copy",
            "canEqual",
            "productArity",
            "productElement",
            "productElementName",
            "productPrefix",
            "_1",
            "_2",
        ).forEach {
            assertTrue(it in declared, "missing declared member $it, declared were: $declared")
        }
    }

    @Test
    fun `the companion declares apply and unapply`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val moduleClass = inspector.moduleClass("kettle.emitted.Point")
        val declared = inspector.declaredNames(moduleClass)
        assertTrue("apply" in declared, "missing companion member apply, declared were: $declared")
        assertTrue("unapply" in declared, "missing companion member unapply, declared were: $declared")
        // unapply is the Scala 3 identity shape (T => T, an irrefutable product match), never
        // Option-wrapping — 04-RESEARCH.md's "State of the Art" and CaseClassGroundTruthTest (04-01) both
        // confirm this is what real scalac itself emits for a case class's default unapply.
        assertFalse(
            UNIT.objectDef!!
                .methods
                .single { it.name == "unapply" }
                .returnType
                .toString()
                .contains("Option"),
        )
    }

    private fun writeUnit(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        Scala3TastyEmitter().writeTo(UNIT, outDir, createRootClassFile = true)
        return outDir
    }

    private companion object {
        val INT = Scala3TypeRef("scala", "Int")
        val POINT = Scala3TypeRef("kettle.emitted", "Point")
        val ANY = Scala3TypeRef.ANY
        val BOOLEAN = Scala3TypeRef("scala", "Boolean")
        val STRING = Scala3TypeRef("java.lang", "String")

        val CLASS_DEF =
            Scala3ClassDef(
                packageName = "kettle.emitted",
                simpleName = "Point",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE),
                isCase = true,
                ctorParams = listOf(Scala3Param("x", INT), Scala3Param("y", INT)),
                caseAccessors = listOf(Scala3ValDef("x", INT), Scala3ValDef("y", INT)),
                methods =
                    listOf(
                        Scala3DefDef("copy", POINT, params = listOf(Scala3Param("x", INT), Scala3Param("y", INT))),
                        Scala3DefDef("equals", BOOLEAN, params = listOf(Scala3Param("that", ANY))),
                        Scala3DefDef("hashCode", INT, hasParamClause = false),
                        Scala3DefDef("toString", STRING, hasParamClause = false),
                        Scala3DefDef("canEqual", BOOLEAN, params = listOf(Scala3Param("that", ANY))),
                        Scala3DefDef("productArity", INT, hasParamClause = false),
                        Scala3DefDef("productPrefix", STRING, hasParamClause = false),
                        Scala3DefDef("productElement", ANY, params = listOf(Scala3Param("n", INT))),
                        Scala3DefDef("productElementName", STRING, params = listOf(Scala3Param("n", INT))),
                        Scala3DefDef("_1", INT, hasParamClause = false),
                        Scala3DefDef("_2", INT, hasParamClause = false),
                    ),
            )

        val OBJECT_DEF =
            Scala3ObjectDef(
                packageName = "kettle.emitted",
                simpleName = "Point",
                methods =
                    listOf(
                        Scala3DefDef("apply", POINT, params = listOf(Scala3Param("x", INT), Scala3Param("y", INT))),
                        // Scala 3's default case-class unapply is the identity function (T => T), relying
                        // on the irrefutable product-match protocol — NOT Option[Point]. See the KDoc above
                        // and the negative assertion in "the companion declares apply and unapply".
                        Scala3DefDef("unapply", POINT, params = listOf(Scala3Param($$"x$1", POINT))),
                    ),
            )

        val UNIT = Scala3SourceUnit("kettle.emitted", "Point", CLASS_DEF, OBJECT_DEF)
    }
}
