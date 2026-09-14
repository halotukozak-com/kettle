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
 * Hand-built-model-through-real-scalac proof of 08-07's companion-object-member nested-class model: the
 * placement 08-03-SUMMARY.md's `## Feasibility verdict for 08-07` recommends, and every subsequent Task
 * in this plan implements.
 *
 * `Root` is a sealed trait; `Inner`/`Other` are its two direct children, DECLARED AS MEMBERS OF `Root`'s
 * OWN COMPANION OBJECT (`Scala3ObjectDef.nestedClasses`/`nestedObjects`) — never as class-body-nested
 * `Scala3ClassDef`s. Root's own `@Child` annotations carry OWNER-QUALIFIED type arguments
 * (`Scala3TypeRef(owner = Root)`), pickling through `Scala3TreePickler.typeRef`'s existing
 * `ref.owner != null` branch as `TYPEREF Inner -> THIS -> TYPEREF Root$ -> TERMREFpkg kettle.emitted` — the
 * SAME by-name shape `Mirror.Product` and the enum case-val `@Child` already use.
 *
 * This is the real proof that the owner-qualified `@Child` argument works in its expanded by-name form,
 * which 08-03 could not measure directly (real dotc emitted a `SHAREDtype` back-reference in that one
 * fixture) — see `SealedHierarchySynthesis.childAnnotations`'s own KDoc for the reasoning this test closes
 * the gap on.
 *
 * ONE `Scala3SourceUnit` (`ROOT_UNIT`) is written — no separate unit for `Inner`/`Other` — because 08-03
 * measured `NESTED_CLASS_TASTY_FILE_LAYOUT`: a nested class's TYPEDEF (plus its own companion pair) lives
 * entirely inside the outer's own `.tasty` file.
 */
class NestedClassShapeAcceptanceTest {
    @Test
    fun `a nested case class is constructed as Root dot Inner from real scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val source =
            """
            package kettle.consumer

            object C {
              val r: kettle.emitted.Root = kettle.emitted.Root.Inner("x")
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to source),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            ok.success,
            "scalac rejected constructing the companion-object-member nested case class:\n" + ok.output,
        )
    }

    @Test
    fun `an exhaustive match over both nested cases compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val r: kettle.emitted.Root = kettle.emitted.Root.Inner("x")
              val n: Int = r match {
                case i: kettle.emitted.Root.Inner => 0
                case o: kettle.emitted.Root.Other => 1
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
        // The load-bearing assertion: under -Werror a non-exhaustivity warning becomes a hard error, so a
        // clean, zero-output pass IS the proof the owner-qualified @Child metadata was written AND read.
        assertTrue(
            ok.success,
            "scalac rejected an exhaustive match over the nested-child hierarchy under -Werror:\n" + ok.output,
        )
        assertTrue(ok.output.isBlank(), "expected zero warnings on an exhaustive match, got:\n" + ok.output)
    }

    @Test
    fun `a match missing one nested case is genuinely diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object D {
              val r: kettle.emitted.Root = kettle.emitted.Root.Inner("x")
              val n: Int = r match {
                case i: kettle.emitted.Root.Inner => 0
              }
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("D.scala" to consumer),
                tmp.resolve("out3"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        // Without this negative control, the previous test would pass even if SEALED/@Child never reached
        // the TASTY at all.
        assertFalse(ok.success, "expected a match missing the Other branch to fail under -Werror:\n" + ok.output)
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    @Test
    fun `the nested case class destructures via its owner-qualified unapply`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val r: kettle.emitted.Root = kettle.emitted.Root.Inner("x")
              val n: Int = r match {
                case kettle.emitted.Root.Inner(v) => v.length
                case _: kettle.emitted.Root.Other => -1
              }
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out4"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected destructuring the nested case class via unapply:\n" + ok.output)
    }

    private fun writeUnit(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        Scala3TastyEmitter().writeTo(ROOT_UNIT, outDir, createRootClassFile = true)
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        val STRING = Scala3TypeRef("java.lang", "String")

        val ROOT = Scala3TypeRef(PKG, "Root")

        // Owner-qualified @Child arguments -- Scala3TypeRef.owner, never a plain package-rooted ref, per
        // the companion-object-member model.
        val INNER_REF = Scala3TypeRef("", "Inner", owner = ROOT)
        val OTHER_REF = Scala3TypeRef("", "Other", owner = ROOT)

        val ANY = Scala3TypeRef.ANY
        val BOOLEAN = Scala3TypeRef("scala", "Boolean")
        val INT = Scala3TypeRef("scala", "Int")

        /**
         * The one-field-case-class member set -- mirrors `CaseClassSynthesis.classMembers`'s own real
         * output (kettle-mapper is not a dependency of this module's tests, so this is hand-written the
         * SAME way `CaseClassShapeAcceptanceTest.CLASS_DEF` hand-writes Point's own two-field member set).
         * Missing this list is exactly what left the destructuring test below rejected by real scalac
         * ("not a valid result type of an unapply method of an extractor") on the first attempt -- a case
         * class with no `_1`/`productArity`/... does not satisfy dotc's PRODUCT-MATCH extractor shape.
         */
        fun caseMembers(selfType: Scala3TypeRef, valueType: Scala3TypeRef): List<Scala3DefDef> = listOf(
            Scala3DefDef("copy", selfType, params = listOf(Scala3Param("value", valueType))),
            Scala3DefDef("equals", BOOLEAN, params = listOf(Scala3Param("that", ANY))),
            Scala3DefDef("hashCode", INT, hasParamClause = false),
            Scala3DefDef("toString", Scala3TypeRef("java.lang", "String"), hasParamClause = false),
            Scala3DefDef("canEqual", BOOLEAN, params = listOf(Scala3Param("that", ANY))),
            Scala3DefDef("productArity", INT, hasParamClause = false),
            Scala3DefDef("productPrefix", Scala3TypeRef("java.lang", "String"), hasParamClause = false),
            Scala3DefDef("productElement", ANY, params = listOf(Scala3Param("n", INT))),
            Scala3DefDef(
                "productElementName",
                Scala3TypeRef("java.lang", "String"),
                params = listOf(Scala3Param("n", INT)),
            ),
            Scala3DefDef("_1", valueType, hasParamClause = false),
        )

        val ROOT_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Root",
                isTrait = true,
                // Mandatory: 03-08 measured a trait needs java.lang.Object explicit in its own parents.
                traitParents = listOf(Scala3TypeRef.OBJECT),
                isSealed = true,
                annotations =
                    listOf(
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = INNER_REF),
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = OTHER_REF),
                    ),
            )

        val INNER_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Inner",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, ROOT),
                isCase = true,
                ctorParams = listOf(Scala3Param("value", STRING)),
                caseAccessors = listOf(Scala3ValDef("value", STRING)),
                methods = caseMembers(INNER_REF, STRING),
                owner = ROOT,
            )
        val INNER_COMPANION =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Inner",
                methods =
                    listOf(
                        Scala3DefDef("apply", INNER_REF, params = listOf(Scala3Param("value", STRING))),
                        Scala3DefDef("unapply", INNER_REF, params = listOf(Scala3Param($$"x$1", INNER_REF))),
                    ),
            )

        val OTHER_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Other",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, ROOT),
                isCase = true,
                ctorParams = listOf(Scala3Param("value", STRING)),
                caseAccessors = listOf(Scala3ValDef("value", STRING)),
                methods = caseMembers(OTHER_REF, STRING),
                owner = ROOT,
            )
        val OTHER_COMPANION =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Other",
                methods =
                    listOf(
                        Scala3DefDef("apply", OTHER_REF, params = listOf(Scala3Param("value", STRING))),
                        Scala3DefDef("unapply", OTHER_REF, params = listOf(Scala3Param($$"x$1", OTHER_REF))),
                    ),
            )

        val ROOT_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Root",
                nestedClasses = listOf(INNER_CLASS, OTHER_CLASS),
                nestedObjects = listOf(INNER_COMPANION, OTHER_COMPANION),
            )

        // ONE Scala3SourceUnit -- Inner/Other have no unit of their own. See the class KDoc.
        val ROOT_UNIT = Scala3SourceUnit(PKG, "Root", ROOT_CLASS, ROOT_OBJECT)
    }
}
