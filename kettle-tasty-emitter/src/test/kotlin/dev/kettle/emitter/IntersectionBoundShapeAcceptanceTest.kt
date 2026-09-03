package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves real scalac 3.8.4 unpickles Kettle's emitted `ANDtype` (tag 165) intersection upper bound
 * (BOUNDS-01, Phase 15) — for a METHOD-level type parameter (`selfAwareConstructorLevelTypeParam` →
 * `TYPEBOUNDStpt` slot) AND a CLASS-level type parameter (`classLevelTypeParam` → `TYPEBOUNDS` slot),
 * over hand-built `Scala3SourceUnit`s only.
 *
 * This is also the "readback experiment" `15-ANDTYPE-VERDICT.md` Table A step 3 calls for: real scalac
 * natively encodes the method/ctor slot as `APPLIEDtpt(scala.&)`, NOT `ANDtype`, but `ANDtype` is a
 * `Type`-category tag and Kettle already writes a bare `TYPEREF` unwrapped in that slot which scalac
 * accepts — so a bare `ANDtype` there is expected to unpickle cleanly too. If these tests are green,
 * ONE shared `upperBoundTree`/`andType` writer suffices for all three type-param sites.
 *
 * Proves TASTY shape + typecheck-time resolution only, NOT runtime — that is
 * `MultipleUpperBoundsAcceptanceTest` (rung-3, real Kotlin). The one-bound-only negative control is the
 * discriminator: without it, a writer that silently dropped the second operand would still pass every
 * positive assertion.
 */
class IntersectionBoundShapeAcceptanceTest {
    @Test
    fun `scalac resolves a method-level intersection-bounded type parameter`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            class AB extends kettle.emitted.A, kettle.emitted.B

            object Use {
              def go(x: AB): AB = kettle.emitted.Ops.pick(x)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("Use.scala" to consumer),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected a method-level `T <: A & B` bound:\n" + ok.output)
    }

    @Test
    fun `scalac resolves a class-level intersection-bounded type parameter`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            class ABc extends kettle.emitted.A, kettle.emitted.B

            object UseHolder {
              def widen(h: kettle.emitted.Holder[ABc]): kettle.emitted.Holder[ABc] = h
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("UseHolder.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected a class-level `T <: A & B` bound:\n" + ok.output)
    }

    @Test
    fun `a method-level type argument satisfying only one bound is rejected`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            class OnlyA extends kettle.emitted.A

            object UseBad {
              def go(x: OnlyA): OnlyA = kettle.emitted.Ops.pick(x)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("UseBad.scala" to consumer),
                tmp.resolve("out3"),
                extraClasspath = listOf(dep),
            )
        assertFalse(
            ok.success,
            "expected `pick(OnlyA)` to be rejected — OnlyA is not a `B` — but it compiled:\n" + ok.output,
        )
        assertTrue(
            ok.output.contains("B"),
            "expected the diagnostic to name the unsatisfied bound B:\n" + ok.output,
        )
    }

    @Test
    fun `a class-level type argument satisfying only one bound is rejected`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            class OnlyAh extends kettle.emitted.A

            object UseBadHolder {
              def bad(h: kettle.emitted.Holder[OnlyAh]): Unit = ()
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("UseBadHolder.scala" to consumer),
                tmp.resolve("out4"),
                extraClasspath = listOf(dep),
            )
        assertFalse(
            ok.success,
            "expected `Holder[OnlyAh]` to be rejected — OnlyAh is not a `B` — but it compiled:\n" + ok.output,
        )
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        listOf(A_UNIT, B_UNIT, OPS_UNIT, HOLDER_UNIT).forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        private fun trait(name: String) =
            Scala3SourceUnit(
                PKG,
                name,
                classDef = Scala3ClassDef(PKG, name, isTrait = true, traitParents = listOf(Scala3TypeRef.OBJECT)),
            )

        val A_UNIT = trait("A")
        val B_UNIT = trait("B")

        private val T_INTERSECTION =
            Scala3TypeParam(
                "T",
                upperBound = Scala3TypeRef(PKG, "A"),
                additionalUpperBounds = listOf(Scala3TypeRef(PKG, "B")),
            )

        // object Ops { def pick[T <: A & B](x: T): T }
        val OPS_UNIT =
            Scala3SourceUnit(
                PKG,
                "Ops",
                objectDef =
                    Scala3ObjectDef(
                        packageName = PKG,
                        simpleName = "Ops",
                        methods =
                            listOf(
                                Scala3DefDef(
                                    "pick",
                                    Scala3TypeRef.typeParam("T"),
                                    typeParams = listOf(T_INTERSECTION),
                                    params = listOf(Scala3Param("x", Scala3TypeRef.typeParam("T"))),
                                ),
                            ),
                    ),
            )

        // class Holder[T <: A & B](value: T)
        val HOLDER_UNIT =
            Scala3SourceUnit(
                PKG,
                "Holder",
                classDef =
                    Scala3ClassDef(
                        packageName = PKG,
                        simpleName = "Holder",
                        typeParams = listOf(T_INTERSECTION),
                        classParent = Scala3TypeRef.OBJECT,
                        ctorParams = listOf(Scala3Param("value", Scala3TypeRef.typeParam("T"))),
                    ),
            )
    }
}
