package dev.kettle.emitter

import dev.kettle.emitter.support.writeUnit
import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the case class's TASTY shape through a real Scala 3 compiler over a hand-built `Scala3SourceUnit`:
 * `Scala3TreePickler`'s case-class output is not merely byte-shaped correctly — it round-trips through
 * scalac, is really read (not silently ignored), and a Scala 3 consumer can call and destructure it.
 * Mirrors [ObjectShapeAcceptanceTest]'s structure and `ScalaOracle`/`TastyInspector` usage.
 *
 * This does NOT close the case-class shape end to end: that still needs real Kotlin source driving the
 * mapper and pickler, plus a runtime backing for the companion — a hand-built-fixture pattern like this
 * one is insufficient on its own for closing that out.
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
        val dep = writeUnit(tmp, UNIT)
        val ok = ScalaOracle.compile(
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
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected the emitted case class:\n" + ok.output) { ok.success.shouldBeTrue() }
    }

    @Test
    fun `the consumer can call every synthesized member`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        //language=Scala
        val consumer = """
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
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "scalac rejected a consumer calling every synthesized member:\n" + ok.output,
        ) {
            ok.success.shouldBeTrue()
        }
    }

    @Test
    fun `the consumer can destructure the case class`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              val p: kettle.emitted.Point = kettle.emitted.Point(1, 2)
              val kettle.emitted.Point(a, b) = p: @unchecked
              val sum: Int = p match {
                case kettle.emitted.Point(x, y) => x + y
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected destructuring the emitted case class:\n" + ok.output) { ok.success.shouldBeTrue() }
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        val bad = ScalaOracle.compile(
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
            extraClasspath = [dep],
        )
        withClue("a member the TASTY never declared must not resolve:\n" + bad.output) { bad.success.shouldBeFalse() }
        bad.errorCount shouldBeGreaterThanOrEqualTo 1
    }

    @Test
    fun `tasty-query sees the case-class protocol surface`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass("kettle.emitted.Point")

        val parents = inspector.parentNames(cls)
        parents.shouldExist { it.contains("Product") }
        parents.shouldExist { it.contains("Serializable") }

        val declared = inspector.declaredNames(cls)
        [
            "copy",
            "canEqual",
            "productArity",
            "productElement",
            "productElementName",
            "productPrefix",
            "_1",
            "_2",
        ].forEach {
            declared shouldContain it
        }
    }

    @Test
    fun `the companion declares apply and unapply`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val moduleClass = inspector.moduleClass("kettle.emitted.Point")
        val declared = inspector.declaredNames(moduleClass)
        declared shouldContain "apply"
        declared shouldContain "unapply"
        // unapply is the Scala 3 identity shape (T => T, an irrefutable product match), never
        // Option-wrapping — CaseClassGroundTruthTest confirms this is what real scalac itself emits
        // for a case class's default unapply.
        UNIT.objectDef!!.methods.single { it.name == NES("unapply") }.returnType.toString() shouldNotContain "Option"
    }

    companion {
        val POINT = Scala3TypeRef(NES("kettle.emitted"), NES("Point"))

        val CLASS_DEF = Scala3ClassDef(
            packageName = NES("kettle.emitted"),
            simpleName = NES("Point"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE],
            kind = Scala3CaseClass(
                caseAccessors = [
                    Scala3ValDef(NES("x"), Scala3TypeRef.INT),
                    Scala3ValDef(
                        NES("y"),
                        Scala3TypeRef.INT,
                    ),
                ],
            ),
            ctorParams = [Scala3Param(NES("x"), Scala3TypeRef.INT), Scala3Param(NES("y"), Scala3TypeRef.INT)],
            methods = [
                Scala3DefDef(
                    NES("copy"),
                    POINT,
                    params = [
                        Scala3Param(NES("x"), Scala3TypeRef.INT),
                        Scala3Param(
                            NES("y"),
                            Scala3TypeRef.INT,
                        ),
                    ],
                ),
                Scala3DefDef(
                    NES("equals"),
                    Scala3TypeRef.BOOLEAN,
                    params = [Scala3Param(NES("that"), Scala3TypeRef.ANY)],
                ),
                Scala3DefDef(NES("hashCode"), Scala3TypeRef.INT, hasParamClause = false),
                Scala3DefDef(NES("toString"), Scala3TypeRef.STRING, hasParamClause = false),
                Scala3DefDef(
                    NES("canEqual"),
                    Scala3TypeRef.BOOLEAN,
                    params = [Scala3Param(NES("that"), Scala3TypeRef.ANY)],
                ),
                Scala3DefDef(NES("productArity"), Scala3TypeRef.INT, hasParamClause = false),
                Scala3DefDef(NES("productPrefix"), Scala3TypeRef.STRING, hasParamClause = false),
                Scala3DefDef(
                    NES("productElement"),
                    Scala3TypeRef.ANY,
                    params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
                ),
                Scala3DefDef(
                    NES("productElementName"),
                    Scala3TypeRef.STRING,
                    params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
                ),
                Scala3DefDef(NES("_1"), Scala3TypeRef.INT, hasParamClause = false),
                Scala3DefDef(NES("_2"), Scala3TypeRef.INT, hasParamClause = false),
            ],
        )

        val OBJECT_DEF = Scala3ObjectDef(
            packageName = NES("kettle.emitted"),
            simpleName = NES("Point"),
            methods = [
                Scala3DefDef(
                    NES("apply"),
                    POINT,
                    params = [
                        Scala3Param(NES("x"), Scala3TypeRef.INT),
                        Scala3Param(
                            NES("y"),
                            Scala3TypeRef.INT,
                        ),
                    ],
                ),
                // Scala 3's default case-class unapply is the identity function (T => T), relying
                // on the irrefutable product-match protocol — NOT Option[Point]. See the KDoc above
                // and the negative assertion in "the companion declares apply and unapply".
                Scala3DefDef(NES("unapply"), POINT, params = [Scala3Param(NES($$"x$1"), POINT)]),
            ],
        )

        val UNIT = Scala3SourceUnit(NES("kettle.emitted"), NES("Point"), CLASS_DEF, OBJECT_DEF)
    }
}
