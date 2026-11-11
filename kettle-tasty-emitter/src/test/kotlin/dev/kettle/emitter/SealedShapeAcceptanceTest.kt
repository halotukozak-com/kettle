package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.TermPackageArg
import dev.kettle.model.scala3.TypeArg
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the sealed-hierarchy TASTY shape through a real Scala 3 compiler over hand-built
 * `Scala3SourceUnit`s: `Scala3TreePickler`'s sealed-root and class/object-shaped `@Child` output
 * is not merely byte-shaped correctly — it round-trips through scalac, is really read
 * (not silently ignored), and the exhaustivity metadata it carries is genuinely LIVE. Mirrors
 * `EnumShapeAcceptanceTest`'s structure and `ScalaOracle` usage.
 *
 * Three independent hierarchies, all hand-built, all pickled into ONE shared output directory (each
 * declaration is its own `Scala3SourceUnit` / `.tasty` file, per `Scala3SourceUnit`'s one-tasty-per-root
 * rule):
 *  - `Shape` (sealed trait) / `Circle`, `Square` (case-class children) — the common sealed-hierarchy shape
 *  - `Result` (sealed trait) / `Loaded` (case-class child), `Loading` (a top-level `object` child) —
 *    proves the TOP-LEVEL TERM `@Child` argument shape participates in exhaustiveness too
 *  - `Expr` (sealed ABSTRACT CLASS, not a trait) / `Num` (case-class child whose `classParent` is `Expr`
 *    itself, not `java.lang.Object`) — proves a class-shaped (not trait-shaped) sealed root works
 *
 * This proves the TASTY shape and live exhaustiveness from hand-built fixtures only — it proves NOTHING
 * about real Kotlin source and NOTHING about runtime execution, which for sealed hierarchies is not
 * required at all: `javap` confirms scalac's exhaustiveness checking reads only TASTY, never a JVM-level
 * marker.
 */
class SealedShapeAcceptanceTest {
    @Test
    fun `a pickled sealed trait hierarchy is accepted by real scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val source = """
            package kettle.consumer

            object C {
              val s: kettle.emitted.Shape = kettle.emitted.Circle(1.0)
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to source),
            tmp.resolve("out1"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected the emitted sealed trait hierarchy:\n" + ok.output) { ok.success.shouldBeTrue() }
    }

    @Test
    fun `an exhaustive match over the sealed trait compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              val s: kettle.emitted.Shape = kettle.emitted.Circle(1.0)
              val n: Int = s match {
                case c: kettle.emitted.Circle => 0
                case sq: kettle.emitted.Square => 1
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // This is the assertion that proves the @Child metadata is live: under -Werror a non-exhaustivity
        // warning becomes a hard error, so a clean, zero-output pass IS the proof it was both written and
        // interpreted.
        withClue(
            "scalac rejected an exhaustive match over the sealed trait under -Werror:\n" + ok.output,
        ) {
            ok.success.shouldBeTrue()
        }
        ok.output.shouldBeBlank()
    }

    @Test
    fun `a non-exhaustive match over the sealed trait is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              val s: kettle.emitted.Shape = kettle.emitted.Circle(1.0)
              val n: Int = s match {
                case c: kettle.emitted.Circle => 0
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // If this ever measures success == true, that is a REAL FINDING about the emitted @Child metadata
        // (it would mean the exhaustivity check silently didn't fire) — not something to weaken the
        // assertion for.
        withClue(
            "expected a non-exhaustive match over the sealed trait to fail under -Werror:\n" + ok.output,
        ) {
            ok.success.shouldBeFalse()
        }
        withClue("expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output) {
            ok.output shouldContain Regex("exhaustiv|match", RegexOption.IGNORE_CASE)
        }
    }

    @Test
    fun `an object child participates in exhaustiveness`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val exhaustive = """
            package kettle.consumer

            object C {
              val r: kettle.emitted.Result = kettle.emitted.Loading
              val n: Int = r match {
                case kettle.emitted.Loading => 0
                case l: kettle.emitted.Loaded => 1
              }
            }
        """.trimIndent()
        val okExhaustive = ScalaOracle.compile(
            mapOf("C.scala" to exhaustive),
            tmp.resolve("out4a"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "scalac rejected an exhaustive match over Result (object + case-class children) under -Werror:\n" +
                okExhaustive.output,
        ) {
            okExhaustive.success.shouldBeTrue()
        }
        okExhaustive.output.shouldBeBlank()

        //language=Scala
        val nonExhaustive = """
            package kettle.consumer

            object D {
              val r: kettle.emitted.Result = kettle.emitted.Loading
              val n: Int = r match {
                case l: kettle.emitted.Loaded => 1
              }
            }
        """.trimIndent()
        val okNonExhaustive = ScalaOracle.compile(
            mapOf("D.scala" to nonExhaustive),
            tmp.resolve("out4b"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "expected a match missing the Loading (object) branch to fail under -Werror:\n" + okNonExhaustive.output,
        ) {
            okNonExhaustive.success.shouldBeFalse()
        }
        withClue("expected the diagnostic to mention exhaustiveness or the match itself:\n" + okNonExhaustive.output) {
            okNonExhaustive.output shouldContain Regex("exhaustiv|match", RegexOption.IGNORE_CASE)
        }
    }

    @Test
    fun `a sealed abstract class root is accepted and exhaustiveness-checked`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val exhaustive = """
            package kettle.consumer

            object C {
              val e: kettle.emitted.Expr = kettle.emitted.Num(1)
              val n: Int = e match {
                case v: kettle.emitted.Num => 0
                case v: kettle.emitted.Neg => 1
              }
            }
        """.trimIndent()
        val okExhaustive = ScalaOracle.compile(
            mapOf("C.scala" to exhaustive),
            tmp.resolve("out5a"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "scalac rejected an exhaustive match over the sealed abstract class root under -Werror:\n" +
                okExhaustive.output,
        ) {
            okExhaustive.success.shouldBeTrue()
        }
        okExhaustive.output.shouldBeBlank()

        // Scala 3 has no syntactically valid "zero branch" match { } (that is a parser error, not a
        // semantic exhaustivity diagnostic) -- Expr therefore needs a second child (Neg) so a match
        // covering Num but NOT Neg is both syntactically valid and genuinely non-exhaustive.
        //language=Scala
        val nonExhaustive = """
            package kettle.consumer

            object D {
              val e: kettle.emitted.Expr = kettle.emitted.Num(1)
              val n: Int = e match {
                case v: kettle.emitted.Num => 0
              }
            }
        """.trimIndent()
        val okNonExhaustive = ScalaOracle.compile(
            mapOf("D.scala" to nonExhaustive),
            tmp.resolve("out5b"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "expected a match missing the Neg branch to fail under -Werror:\n" + okNonExhaustive.output,
        ) {
            okNonExhaustive.success.shouldBeFalse()
        }
        withClue("expected the diagnostic to mention exhaustiveness or the match itself:\n" + okNonExhaustive.output) {
            okNonExhaustive.output shouldContain Regex("exhaustiv|match", RegexOption.IGNORE_CASE)
        }
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val source = """
            package kettle.consumer.bad

            object D {
              val s: kettle.emitted.Shape = kettle.emitted.Circle(1.0)
              val n: Int = s match {
                case n: kettle.emitted.NeverDeclared => 0
              }
            }
        """.trimIndent()
        val bad = ScalaOracle.compile(
            mapOf("D.scala" to source),
            tmp.resolve("out6"),
            extraClasspath = [dep],
        )
        withClue("a case the TASTY never declared must not resolve:\n" + bad.output) { bad.success.shouldBeFalse() }
        bad.errorCount shouldBeGreaterThanOrEqualTo 1
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        [
            SHAPE_UNIT,
            CIRCLE_UNIT,
            SQUARE_UNIT,
            RESULT_UNIT,
            LOADED_UNIT,
            LOADING_UNIT,
            EXPR_UNIT,
            NUM_UNIT,
            NEG_UNIT,
        ].forEach { Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true) }
        return outDir
    }

    companion {
        val PKG = NES("kettle.emitted")

        // ---- hierarchy 1: Shape (sealed trait) / Circle, Square (case-class children) ----------

        val SHAPE = Scala3TypeRef(PKG, NES("Shape"))
        val CIRCLE = Scala3TypeRef(PKG, NES("Circle"))
        val SQUARE = Scala3TypeRef(PKG, NES("Square"))

        val SHAPE_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Shape"),
            kind = Scala3Trait,
            // Mandatory: 03-08 measured that a trait needs java.lang.Object explicit in its own
            // parents or real scalac's Erasure phase rejects it with "bad parents".
            traitParents = [Scala3TypeRef.OBJECT],
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TypeArg(CIRCLE)),
                Scala3Annotation(argument = TypeArg(SQUARE)),
            ],
        )
        val SHAPE_UNIT = Scala3SourceUnit(PKG, NES("Shape"), classDef = SHAPE_CLASS)

        val CIRCLE_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Circle"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, SHAPE],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("radius"), Scala3TypeRef.DOUBLE)]),
            ctorParams = [Scala3Param(NES("radius"), Scala3TypeRef.DOUBLE)],
        )
        val CIRCLE_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Circle"),
            methods = [
                Scala3DefDef(NES("apply"), CIRCLE, params = [Scala3Param(NES("radius"), Scala3TypeRef.DOUBLE)]),
                Scala3DefDef(NES("unapply"), CIRCLE, params = [Scala3Param(NES($$"x$1"), CIRCLE)]),
            ],
        )
        val CIRCLE_UNIT = Scala3SourceUnit(PKG, NES("Circle"), CIRCLE_CLASS, CIRCLE_OBJECT)

        val SQUARE_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Square"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, SHAPE],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("side"), Scala3TypeRef.DOUBLE)]),
            ctorParams = [Scala3Param(NES("side"), Scala3TypeRef.DOUBLE)],
        )
        val SQUARE_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Square"),
            methods = [
                Scala3DefDef(NES("apply"), SQUARE, params = [Scala3Param(NES("side"), Scala3TypeRef.DOUBLE)]),
                Scala3DefDef(NES("unapply"), SQUARE, params = [Scala3Param(NES($$"x$1"), SQUARE)]),
            ],
        )
        val SQUARE_UNIT = Scala3SourceUnit(PKG, NES("Square"), SQUARE_CLASS, SQUARE_OBJECT)

        // ---- hierarchy 2: Result (sealed trait) / Loaded (case class), Loading (object) --------

        val RESULT = Scala3TypeRef(PKG, NES("Result"))
        val LOADED = Scala3TypeRef(PKG, NES("Loaded"))

        val RESULT_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Result"),
            kind = Scala3Trait,
            traitParents = [Scala3TypeRef.OBJECT],
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TypeArg(LOADED)),
                Scala3Annotation(argument = TermPackageArg(NES("kettle.emitted"), NES("Loading"))),
            ],
        )
        val RESULT_UNIT = Scala3SourceUnit(PKG, NES("Result"), classDef = RESULT_CLASS)

        val LOADED_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Loaded"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, RESULT],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("value"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.INT)],
        )
        val LOADED_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Loaded"),
            methods = [
                Scala3DefDef(NES("apply"), LOADED, params = [Scala3Param(NES("value"), Scala3TypeRef.INT)]),
                Scala3DefDef(NES("unapply"), LOADED, params = [Scala3Param(NES($$"x$1"), LOADED)]),
            ],
        )
        val LOADED_UNIT = Scala3SourceUnit(PKG, NES("Loaded"), LOADED_CLASS, LOADED_OBJECT)

        val LOADING_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Loading"),
            traitParents = [RESULT],
        )
        val LOADING_UNIT = Scala3SourceUnit(PKG, NES("Loading"), objectDef = LOADING_OBJECT)

        // ---- hierarchy 3: Expr (sealed ABSTRACT CLASS) / Num (case class extending Expr) -------

        val EXPR = Scala3TypeRef(PKG, NES("Expr"))
        val NUM = Scala3TypeRef(PKG, NES("Num"))
        val NEG = Scala3TypeRef(PKG, NES("Neg"))

        // Expr needs TWO children, not one: Scala 3 syntax has no "truly empty" match { } (that is a
        // parser error, not a semantic exhaustivity diagnostic) — with only one child, any syntactically
        // valid non-empty match is automatically exhaustive. Neg exists purely so a real non-exhaustive
        // match (covering Num but not Neg) can exist to be diagnosed.
        val EXPR_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Expr"),
            classParent = Scala3TypeRef.OBJECT,
            isSealed = true,
            isAbstract = true,
            annotations = [
                Scala3Annotation(argument = TypeArg(NUM)),
                Scala3Annotation(argument = TypeArg(NEG)),
            ],
        )
        val EXPR_UNIT = Scala3SourceUnit(PKG, NES("Expr"), classDef = EXPR_CLASS)

        val NUM_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Num"),
            // Parents through the CLASS slot, not a trait mixin — Num's real superclass is Expr
            // itself, not java.lang.Object (05-03's own load-bearing distinction from Circle/Square).
            classParent = EXPR,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("value"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.INT)],
        )
        val NUM_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Num"),
            methods = [
                Scala3DefDef(NES("apply"), NUM, params = [Scala3Param(NES("value"), Scala3TypeRef.INT)]),
                Scala3DefDef(NES("unapply"), NUM, params = [Scala3Param(NES($$"x$1"), NUM)]),
            ],
        )
        val NUM_UNIT = Scala3SourceUnit(PKG, NES("Num"), NUM_CLASS, NUM_OBJECT)

        val NEG_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Neg"),
            classParent = EXPR,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("value"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.INT)],
        )
        val NEG_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Neg"),
            methods = [
                Scala3DefDef(NES("apply"), NEG, params = [Scala3Param(NES("value"), Scala3TypeRef.INT)]),
                Scala3DefDef(NES("unapply"), NEG, params = [Scala3Param(NES($$"x$1"), NEG)]),
            ],
        )
        val NEG_UNIT = Scala3SourceUnit(PKG, NES("Neg"), NEG_CLASS, NEG_OBJECT)
    }
}
