package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves SEALED-01/SEALED-03's TASTY shape through a real Scala 3 compiler over hand-built
 * `Scala3SourceUnit`s: `Scala3TreePickler`'s new sealed-root and class/object-shaped `@Child` output
 * (05-03 Tasks 1/2) is not merely byte-shaped correctly — it round-trips through scalac, is really read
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
 * about real Kotlin source (that is 05-06's job) and NOTHING about runtime execution, which for sealed
 * hierarchies is not required at all: 05-RESEARCH.md Pattern 4 verified by `javap` that scalac's
 * exhaustiveness checking reads only TASTY, never a JVM-level marker. `SEALED-01`/`SEALED-02`/`SEALED-03`
 * deliberately stay `[ ]` Pending in `.planning/REQUIREMENTS.md` after this plan — only 05-06, which drives
 * the mapper and pickler from real Kotlin source, may close them.
 */
class SealedShapeAcceptanceTest {
    @Test
    fun `a pickled sealed trait hierarchy is accepted by real scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val source =
            """
            package kettle.consumer

            object C {
              val s: kettle.emitted.Shape = kettle.emitted.Circle(1.0)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to source),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected the emitted sealed trait hierarchy:\n" + ok.output)
    }

    @Test
    fun `an exhaustive match over the sealed trait compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val s: kettle.emitted.Shape = kettle.emitted.Circle(1.0)
              val n: Int = s match {
                case c: kettle.emitted.Circle => 0
                case sq: kettle.emitted.Square => 1
              }
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        // This is the assertion that proves the @Child metadata is live: under -Werror a non-exhaustivity
        // warning becomes a hard error, so a clean, zero-output pass IS the proof it was both written and
        // interpreted.
        assertTrue(ok.success, "scalac rejected an exhaustive match over the sealed trait under -Werror:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings on an exhaustive match, got:\n" + ok.output)
    }

    @Test
    fun `a non-exhaustive match over the sealed trait is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val s: kettle.emitted.Shape = kettle.emitted.Circle(1.0)
              val n: Int = s match {
                case c: kettle.emitted.Circle => 0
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
        // If this ever measures success == true, that is a REAL FINDING about the emitted @Child metadata
        // (it would mean the exhaustivity check silently didn't fire) — not something to weaken the
        // assertion for.
        assertFalse(
            ok.success,
            "expected a non-exhaustive match over the sealed trait to fail under -Werror:\n" + ok.output,
        )
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    @Test
    fun `an object child participates in exhaustiveness`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val exhaustive =
            """
            package kettle.consumer

            object C {
              val r: kettle.emitted.Result = kettle.emitted.Loading
              val n: Int = r match {
                case kettle.emitted.Loading => 0
                case l: kettle.emitted.Loaded => 1
              }
            }
            """.trimIndent()
        val okExhaustive =
            ScalaOracle.compile(
                mapOf("C.scala" to exhaustive),
                tmp.resolve("out4a"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            okExhaustive.success,
            "scalac rejected an exhaustive match over Result (object + case-class children) under -Werror:\n" +
                okExhaustive.output,
        )
        assertTrue(okExhaustive.output.isBlank(), "expected zero warnings, got:\n" + okExhaustive.output)

        //language=Scala
        val nonExhaustive =
            """
            package kettle.consumer

            object D {
              val r: kettle.emitted.Result = kettle.emitted.Loading
              val n: Int = r match {
                case l: kettle.emitted.Loaded => 1
              }
            }
            """.trimIndent()
        val okNonExhaustive =
            ScalaOracle.compile(
                mapOf("D.scala" to nonExhaustive),
                tmp.resolve("out4b"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertFalse(
            okNonExhaustive.success,
            "expected a match missing the Loading (object) branch to fail under -Werror:\n" + okNonExhaustive.output,
        )
        assertTrue(
            okNonExhaustive.output.contains("exhaustiv", ignoreCase = true) ||
                okNonExhaustive.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + okNonExhaustive.output,
        )
    }

    @Test
    fun `a sealed abstract class root is accepted and exhaustiveness-checked`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val exhaustive =
            """
            package kettle.consumer

            object C {
              val e: kettle.emitted.Expr = kettle.emitted.Num(1)
              val n: Int = e match {
                case v: kettle.emitted.Num => 0
                case v: kettle.emitted.Neg => 1
              }
            }
            """.trimIndent()
        val okExhaustive =
            ScalaOracle.compile(
                mapOf("C.scala" to exhaustive),
                tmp.resolve("out5a"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            okExhaustive.success,
            "scalac rejected an exhaustive match over the sealed abstract class root under -Werror:\n" +
                okExhaustive.output,
        )
        assertTrue(okExhaustive.output.isBlank(), "expected zero warnings, got:\n" + okExhaustive.output)

        // Scala 3 has no syntactically valid "zero branch" match { } (that is a parser error, not a
        // semantic exhaustivity diagnostic) -- Expr therefore needs a second child (Neg) so a match
        // covering Num but NOT Neg is both syntactically valid and genuinely non-exhaustive.
        //language=Scala
        val nonExhaustive =
            """
            package kettle.consumer

            object D {
              val e: kettle.emitted.Expr = kettle.emitted.Num(1)
              val n: Int = e match {
                case v: kettle.emitted.Num => 0
              }
            }
            """.trimIndent()
        val okNonExhaustive =
            ScalaOracle.compile(
                mapOf("D.scala" to nonExhaustive),
                tmp.resolve("out5b"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertFalse(
            okNonExhaustive.success,
            "expected a match missing the Neg branch to fail under -Werror:\n" + okNonExhaustive.output,
        )
        assertTrue(
            okNonExhaustive.output.contains("exhaustiv", ignoreCase = true) ||
                okNonExhaustive.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + okNonExhaustive.output,
        )
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val source =
            """
            package kettle.consumer.bad

            object D {
              val s: kettle.emitted.Shape = kettle.emitted.Circle(1.0)
              val n: Int = s match {
                case n: kettle.emitted.NeverDeclared => 0
              }
            }
            """.trimIndent()
        val bad =
            ScalaOracle.compile(
                mapOf("D.scala" to source),
                tmp.resolve("out6"),
                extraClasspath = listOf(dep),
            )
        assertFalse(bad.success, "a case the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        listOf(
            SHAPE_UNIT,
            CIRCLE_UNIT,
            SQUARE_UNIT,
            RESULT_UNIT,
            LOADED_UNIT,
            LOADING_UNIT,
            EXPR_UNIT,
            NUM_UNIT,
            NEG_UNIT,
        ).forEach { Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true) }
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        val DOUBLE = Scala3TypeRef("scala", "Double")
        val INT = Scala3TypeRef("scala", "Int")

        // ---- hierarchy 1: Shape (sealed trait) / Circle, Square (case-class children) ----------

        val SHAPE = Scala3TypeRef(PKG, "Shape")
        val CIRCLE = Scala3TypeRef(PKG, "Circle")
        val SQUARE = Scala3TypeRef(PKG, "Square")

        val SHAPE_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Shape",
                isTrait = true,
                // Mandatory: 03-08 measured that a trait needs java.lang.Object explicit in its own
                // parents or real scalac's Erasure phase rejects it with "bad parents".
                traitParents = listOf(Scala3TypeRef.OBJECT),
                isSealed = true,
                annotations =
                    listOf(
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = CIRCLE),
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = SQUARE),
                    ),
            )
        val SHAPE_UNIT = Scala3SourceUnit(PKG, "Shape", classDef = SHAPE_CLASS)

        val CIRCLE_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Circle",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, SHAPE),
                isCase = true,
                ctorParams = listOf(Scala3Param("radius", DOUBLE)),
                caseAccessors = listOf(Scala3ValDef("radius", DOUBLE)),
            )
        val CIRCLE_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Circle",
                methods =
                    listOf(
                        Scala3DefDef("apply", CIRCLE, params = listOf(Scala3Param("radius", DOUBLE))),
                        Scala3DefDef("unapply", CIRCLE, params = listOf(Scala3Param($$"x$1", CIRCLE))),
                    ),
            )
        val CIRCLE_UNIT = Scala3SourceUnit(PKG, "Circle", CIRCLE_CLASS, CIRCLE_OBJECT)

        val SQUARE_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Square",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, SHAPE),
                isCase = true,
                ctorParams = listOf(Scala3Param("side", DOUBLE)),
                caseAccessors = listOf(Scala3ValDef("side", DOUBLE)),
            )
        val SQUARE_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Square",
                methods =
                    listOf(
                        Scala3DefDef("apply", SQUARE, params = listOf(Scala3Param("side", DOUBLE))),
                        Scala3DefDef("unapply", SQUARE, params = listOf(Scala3Param($$"x$1", SQUARE))),
                    ),
            )
        val SQUARE_UNIT = Scala3SourceUnit(PKG, "Square", SQUARE_CLASS, SQUARE_OBJECT)

        // ---- hierarchy 2: Result (sealed trait) / Loaded (case class), Loading (object) --------

        val RESULT = Scala3TypeRef(PKG, "Result")
        val LOADED = Scala3TypeRef(PKG, "Loaded")

        val RESULT_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Result",
                isTrait = true,
                traitParents = listOf(Scala3TypeRef.OBJECT),
                isSealed = true,
                annotations =
                    listOf(
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = LOADED),
                        Scala3Annotation(
                            Scala3TypeRef.CHILD_ANNOTATION,
                            termArgumentPackage = "kettle.emitted",
                            termArgumentName = "Loading",
                        ),
                    ),
            )
        val RESULT_UNIT = Scala3SourceUnit(PKG, "Result", classDef = RESULT_CLASS)

        val LOADED_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Loaded",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, RESULT),
                isCase = true,
                ctorParams = listOf(Scala3Param("value", INT)),
                caseAccessors = listOf(Scala3ValDef("value", INT)),
            )
        val LOADED_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Loaded",
                methods =
                    listOf(
                        Scala3DefDef("apply", LOADED, params = listOf(Scala3Param("value", INT))),
                        Scala3DefDef("unapply", LOADED, params = listOf(Scala3Param($$"x$1", LOADED))),
                    ),
            )
        val LOADED_UNIT = Scala3SourceUnit(PKG, "Loaded", LOADED_CLASS, LOADED_OBJECT)

        val LOADING_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Loading",
                traitParents = listOf(RESULT),
            )
        val LOADING_UNIT = Scala3SourceUnit(PKG, "Loading", objectDef = LOADING_OBJECT)

        // ---- hierarchy 3: Expr (sealed ABSTRACT CLASS) / Num (case class extending Expr) -------

        val EXPR = Scala3TypeRef(PKG, "Expr")
        val NUM = Scala3TypeRef(PKG, "Num")
        val NEG = Scala3TypeRef(PKG, "Neg")

        // Expr needs TWO children, not one: Scala 3 syntax has no "truly empty" match { } (that is a
        // parser error, not a semantic exhaustivity diagnostic) — with only one child, any syntactically
        // valid non-empty match is automatically exhaustive. Neg exists purely so a real non-exhaustive
        // match (covering Num but not Neg) can exist to be diagnosed.
        val EXPR_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Expr",
                isTrait = false,
                classParent = Scala3TypeRef.OBJECT,
                isSealed = true,
                isAbstract = true,
                annotations =
                    listOf(
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = NUM),
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = NEG),
                    ),
            )
        val EXPR_UNIT = Scala3SourceUnit(PKG, "Expr", classDef = EXPR_CLASS)

        val NUM_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Num",
                // Parents through the CLASS slot, not a trait mixin — Num's real superclass is Expr
                // itself, not java.lang.Object (05-03's own load-bearing distinction from Circle/Square).
                classParent = EXPR,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE),
                isCase = true,
                ctorParams = listOf(Scala3Param("value", INT)),
                caseAccessors = listOf(Scala3ValDef("value", INT)),
            )
        val NUM_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Num",
                methods =
                    listOf(
                        Scala3DefDef("apply", NUM, params = listOf(Scala3Param("value", INT))),
                        Scala3DefDef("unapply", NUM, params = listOf(Scala3Param($$"x$1", NUM))),
                    ),
            )
        val NUM_UNIT = Scala3SourceUnit(PKG, "Num", NUM_CLASS, NUM_OBJECT)

        val NEG_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Neg",
                classParent = EXPR,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE),
                isCase = true,
                ctorParams = listOf(Scala3Param("value", INT)),
                caseAccessors = listOf(Scala3ValDef("value", INT)),
            )
        val NEG_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Neg",
                methods =
                    listOf(
                        Scala3DefDef("apply", NEG, params = listOf(Scala3Param("value", INT))),
                        Scala3DefDef("unapply", NEG, params = listOf(Scala3Param($$"x$1", NEG))),
                    ),
            )
        val NEG_UNIT = Scala3SourceUnit(PKG, "Neg", NEG_CLASS, NEG_OBJECT)
    }
}
