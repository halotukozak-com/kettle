package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves real scalac 3.8.4 unpickles Kettle's emitted `ANDtype` (tag 165) intersection upper bound
 * — for a METHOD-level type parameter (`selfAwareConstructorLevelTypeParam` →
 * `TYPEBOUNDStpt` slot) AND a CLASS-level type parameter (`classLevelTypeParam` → `TYPEBOUNDS` slot),
 * over hand-built `Scala3SourceUnit`s only.
 *
 * This is also the readback experiment that showed real scalac natively encodes the method/ctor slot as
 * `APPLIEDtpt(scala.&)`, NOT `ANDtype`, but `ANDtype` is a `Type`-category tag and Kettle already writes a
 * bare `TYPEREF` unwrapped in that slot which scalac accepts — so a bare `ANDtype` there is expected to
 * unpickle cleanly too. If these tests are green, ONE shared `upperBoundTree`/`andType` writer suffices
 * for all three type-param sites.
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
        val consumer = """
            package kettle.consumer

            class AB extends kettle.emitted.A, kettle.emitted.B

            object Use {
              def go(x: AB): AB = kettle.emitted.Ops.pick(x)
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("Use.scala" to consumer),
            tmp.resolve("out1"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected a method-level `T <: A & B` bound:\n" + ok.output) {
            ok.success.shouldBeTrue()
        }
    }

    @Test
    fun `scalac resolves a class-level intersection-bounded type parameter`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            class ABc extends kettle.emitted.A, kettle.emitted.B

            object UseHolder {
              def widen(h: kettle.emitted.Holder[ABc]): kettle.emitted.Holder[ABc] = h
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UseHolder.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected a class-level `T <: A & B` bound:\n" + ok.output) {
            ok.success.shouldBeTrue()
        }
    }

    @Test
    fun `a method-level type argument satisfying only one bound is rejected`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            class OnlyA extends kettle.emitted.A

            object UseBad {
              def go(x: OnlyA): OnlyA = kettle.emitted.Ops.pick(x)
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UseBad.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep],
        )
        withClue("expected `pick(OnlyA)` to be rejected — OnlyA is not a `B` — but it compiled:\n" + ok.output) {
            ok.success.shouldBeFalse()
        }
        withClue("expected the diagnostic to name the unsatisfied bound B") {
            ok.output shouldContain "B"
        }
    }

    @Test
    fun `a class-level type argument satisfying only one bound is rejected`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            class OnlyAh extends kettle.emitted.A

            object UseBadHolder {
              def bad(h: kettle.emitted.Holder[OnlyAh]): Unit = ()
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UseBadHolder.scala" to consumer),
            tmp.resolve("out4"),
            extraClasspath = [dep],
        )
        withClue(
            "expected `Holder[OnlyAh]` to be rejected — OnlyAh is not a `B` — but it compiled:\n" + ok.output,
        ) {
            ok.success.shouldBeFalse()
        }
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        [A_UNIT, B_UNIT, OPS_UNIT, HOLDER_UNIT].forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    companion {
        val PKG = NES("kettle.emitted")

        private fun trait(name: String) = Scala3SourceUnit(
            PKG,
            NES(name),
            classDef = Scala3ClassDef(PKG, NES(name), kind = Scala3Trait, traitParents = [Scala3TypeRef.OBJECT]),
        )

        val A_UNIT = trait("A")
        val B_UNIT = trait("B")

        private val T_INTERSECTION = Scala3TypeParam(
            NES("T"),
            upperBound = Scala3TypeRef(PKG, NES("A")),
            additionalUpperBounds = [Scala3TypeRef(PKG, NES("B"))],
        )

        // object Ops { def pick[T <: A & B](x: T): T }
        val OPS_UNIT = Scala3SourceUnit(
            PKG,
            NES("Ops"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES("Ops"),
                methods = [
                    Scala3DefDef(
                        NES("pick"),
                        Scala3TypeRef.typeParam(NES("T")),
                        typeParams = [T_INTERSECTION],
                        params = [Scala3Param(NES("x"), Scala3TypeRef.typeParam(NES("T")))],
                    ),
                ],
            ),
        )

        // class Holder[T <: A & B](value: T)
        val HOLDER_UNIT = Scala3SourceUnit(
            PKG,
            NES("Holder"),
            classDef = Scala3ClassDef(
                packageName = PKG,
                simpleName = NES("Holder"),
                typeParams = [T_INTERSECTION],
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.typeParam(NES("T")))],
            ),
        )
    }
}
