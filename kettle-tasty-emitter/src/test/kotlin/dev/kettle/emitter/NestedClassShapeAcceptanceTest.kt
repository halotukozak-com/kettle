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
import dev.kettle.model.scala3.TypeArg
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Hand-built-model-through-real-scalac proof of the companion-object-member nested-class model: the
 * recommended placement that every subsequent step implements.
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
        val source = """
            package kettle.consumer

            object C {
              val r: kettle.emitted.Root = kettle.emitted.Root.Inner("x")
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to source),
            tmp.resolve("out1"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected constructing the companion-object-member nested case class:\n" + ok.output) {
            ok.success.shouldBeTrue()
        }
    }

    @Test
    fun `an exhaustive match over both nested cases compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              val r: kettle.emitted.Root = kettle.emitted.Root.Inner("x")
              val n: Int = r match {
                case i: kettle.emitted.Root.Inner => 0
                case o: kettle.emitted.Root.Other => 1
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // The load-bearing assertion: under -Werror a non-exhaustivity warning becomes a hard error, so a
        // clean, zero-output pass IS the proof the owner-qualified @Child metadata was written AND read.
        withClue("scalac rejected an exhaustive match over the nested-child hierarchy under -Werror:\n" + ok.output) {
            ok.success.shouldBeTrue()
        }
        ok.output.shouldBeBlank()
    }

    @Test
    fun `a match missing one nested case is genuinely diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object D {
              val r: kettle.emitted.Root = kettle.emitted.Root.Inner("x")
              val n: Int = r match {
                case i: kettle.emitted.Root.Inner => 0
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("D.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // Without this negative control, the previous test would pass even if SEALED/@Child never reached
        // the TASTY at all.
        withClue("expected a match missing the Other branch to fail under -Werror:\n" + ok.output) {
            ok.success.shouldBeFalse()
        }
        withClue("expected the diagnostic to mention exhaustiveness or the match itself") {
            ok.output shouldContain Regex("exhaustiv|match", RegexOption.IGNORE_CASE)
        }
    }

    @Test
    fun `the nested case class destructures via its owner-qualified unapply`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              val r: kettle.emitted.Root = kettle.emitted.Root.Inner("x")
              val n: Int = r match {
                case kettle.emitted.Root.Inner(v) => v.length
                case _: kettle.emitted.Root.Other => -1
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out4"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected destructuring the nested case class via unapply:\n" + ok.output) {
            ok.success.shouldBeTrue()
        }
    }

    private fun writeUnit(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        Scala3TastyEmitter().writeTo(ROOT_UNIT, outDir, createRootClassFile = true)
        return outDir
    }

    companion {
        val PKG = NES("kettle.emitted")

        val ROOT = Scala3TypeRef(PKG, NES("Root"))

        // Owner-qualified @Child arguments -- Scala3TypeRef.owner, never a plain package-rooted ref, per
        // the companion-object-member model.
        val INNER_REF = Scala3TypeRef(null, NES("Inner"), owner = ROOT)
        val OTHER_REF = Scala3TypeRef(null, NES("Other"), owner = ROOT)

        /**
         * The one-field-case-class member set -- mirrors `CaseClassSynthesis.classMembers`'s own real
         * output (kettle-mapper is not a dependency of this module's tests, so this is hand-written the
         * SAME way `CaseClassShapeAcceptanceTest.CLASS_DEF` hand-writes Point's own two-field member set).
         * Missing this list is exactly what left the destructuring test below rejected by real scalac
         * ("not a valid result type of an unapply method of an extractor") on the first attempt -- a case
         * class with no `_1`/`productArity`/... does not satisfy dotc's PRODUCT-MATCH extractor shape.
         */
        fun caseMembers(selfType: Scala3TypeRef, valueType: Scala3TypeRef): List<Scala3DefDef> = [
            Scala3DefDef(NES("copy"), selfType, params = [Scala3Param(NES("value"), valueType)]),
            Scala3DefDef(NES("equals"), Scala3TypeRef.BOOLEAN, params = [Scala3Param(NES("that"), Scala3TypeRef.ANY)]),
            Scala3DefDef(NES("hashCode"), Scala3TypeRef.INT, hasParamClause = false),
            Scala3DefDef(NES("toString"), Scala3TypeRef.STRING, hasParamClause = false),
            Scala3DefDef(
                NES("canEqual"),
                Scala3TypeRef.BOOLEAN,
                params = [Scala3Param(NES("that"), Scala3TypeRef.ANY)],
            ),
            Scala3DefDef(NES("productArity"), Scala3TypeRef.INT, hasParamClause = false),
            Scala3DefDef(NES("productPrefix"), Scala3TypeRef.STRING, hasParamClause = false),
            Scala3DefDef(NES("productElement"), Scala3TypeRef.ANY, params = [Scala3Param(NES("n"), Scala3TypeRef.INT)]),
            Scala3DefDef(
                NES("productElementName"),
                Scala3TypeRef.STRING,
                params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
            ),
            Scala3DefDef(NES("_1"), valueType, hasParamClause = false),
        ]

        val ROOT_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Root"),
            kind = Scala3Trait,
            // Mandatory: 03-08 measured a trait needs java.lang.Object explicit in its own parents.
            traitParents = [Scala3TypeRef.OBJECT],
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TypeArg(INNER_REF)),
                Scala3Annotation(argument = TypeArg(OTHER_REF)),
            ],
        )

        val INNER_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Inner"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, ROOT],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("value"), Scala3TypeRef.STRING)]),
            ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.STRING)],
            methods = caseMembers(INNER_REF, Scala3TypeRef.STRING),
            owner = ROOT,
        )
        val INNER_COMPANION = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Inner"),
            methods = [
                Scala3DefDef(NES("apply"), INNER_REF, params = [Scala3Param(NES("value"), Scala3TypeRef.STRING)]),
                Scala3DefDef(NES("unapply"), INNER_REF, params = [Scala3Param(NES($$"x$1"), INNER_REF)]),
            ],
        )

        val OTHER_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Other"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, ROOT],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("value"), Scala3TypeRef.STRING)]),
            ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.STRING)],
            methods = caseMembers(OTHER_REF, Scala3TypeRef.STRING),
            owner = ROOT,
        )
        val OTHER_COMPANION = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Other"),
            methods = [
                Scala3DefDef(NES("apply"), OTHER_REF, params = [Scala3Param(NES("value"), Scala3TypeRef.STRING)]),
                Scala3DefDef(NES("unapply"), OTHER_REF, params = [Scala3Param(NES($$"x$1"), OTHER_REF)]),
            ],
        )

        val ROOT_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Root"),
            nestedClasses = [INNER_CLASS, OTHER_CLASS],
            nestedObjects = [INNER_COMPANION, OTHER_COMPANION],
        )

        // ONE Scala3SourceUnit -- Inner/Other have no unit of their own. See the class KDoc.
        val ROOT_UNIT = Scala3SourceUnit(PKG, NES("Root"), ROOT_CLASS, ROOT_OBJECT)
    }
}
