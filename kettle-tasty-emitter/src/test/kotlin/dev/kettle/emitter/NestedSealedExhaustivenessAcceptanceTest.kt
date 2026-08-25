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
 * Proves SEALED-03 at the hand-built-fixture rung: a Scala 3 `match` over a multi-level Kettle-emitted
 * sealed hierarchy is exhaustiveness-checked correctly at EVERY level, not just the root. Real Kotlin
 * source driving the mapper/pickler end to end is 05-06's job -- this plan proves nothing about real
 * Kotlin, only about the TASTY shape `Scala3TreePickler` already emits (05-03) once hand-assembled into a
 * multi-level `Scala3SourceUnit` graph.
 *
 * The dangerous failure mode this file is built to rule out is a VACUOUS pass: if an intermediate sealed
 * node's own `@Child` list were missing, empty, or silently ignored by scalac, a naive test asserting only
 * that a match *by type* over the intermediate node compiles would still go green -- and a reader could
 * wrongly conclude "exhaustiveness works at every level." The only assertions that actually discriminate
 * are matched exhaustive/non-exhaustive PAIRS that force scalac to DESCEND into the intermediate node's own
 * `@Child` list: a root-level match that expands the intermediate node into its own leaves must compile
 * clean under `-Werror`, and the same match with one leaf removed must be genuinely diagnosed.
 *
 * Sealed-hierarchy exhaustiveness is a TASTY-only mechanism with no JVM-level counterpart
 * (05-RESEARCH.md Pattern 4, `javap`-verified) -- unlike Phase 4's enums, no runtime backing is needed for
 * any of these tests to be meaningful; every assertion here is about real scalac's typechecking/exhaustivity
 * pass over Kettle-emitted TASTY, never about executing emitted bytecode.
 */
class NestedSealedExhaustivenessAcceptanceTest {
    @Test
    fun `a root match covering only the intermediate node is exhaustive`(
        @TempDir tmp: Path,
    ) {
        val dep = writeHierarchy(tmp)
        val consumer =
            "package kettle.consumer\n\nobject C {\n" +
                "  def f(n: kettle.emitted.Nested): Int = n match {\n" +
                "    case c: kettle.emitted.NestedChild => 0\n" +
                "    case o: kettle.emitted.OtherChild  => 1\n" +
                "  }\n}\n"
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            ok.success,
            "scalac rejected a root match covering only the intermediate node under -Werror:\n" + ok.output,
        )
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
    }

    @Test
    fun `a root match that expands the intermediate node into its own leaves is exhaustive`(
        @TempDir tmp: Path,
    ) {
        val dep = writeHierarchy(tmp)
        val consumer =
            "package kettle.consumer\n\nobject C {\n" +
                "  def f(n: kettle.emitted.Nested): Int = n match {\n" +
                "    case a: kettle.emitted.LeafA      => 0\n" +
                "    case b: kettle.emitted.LeafB      => 1\n" +
                "    case o: kettle.emitted.OtherChild => 2\n" +
                "  }\n}\n"
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        // This is the load-bearing test of the whole plan: it can only pass if scalac read NestedChild's
        // OWN @Child list (LeafA, LeafB) and descended into it while checking a match typed over Nested, the
        // ROOT two levels up. Nothing in Nested's own @Child list names LeafA or LeafB -- the only path from
        // Nested to {LeafA, LeafB} runs through NestedChild's own sealed metadata. If NestedChild were
        // emitted unsealed, or with an empty/missing @Child list, this exact match would be genuinely
        // non-exhaustive and -Werror would fail it.
        assertTrue(
            ok.success,
            "scalac rejected a root match that expands the intermediate node into its own leaves under -Werror:\n" +
                ok.output,
        )
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
    }

    @Test
    fun `a root match that expands the intermediate node but omits one leaf is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeHierarchy(tmp)
        val consumer =
            "package kettle.consumer\n\nobject C {\n" +
                "  def f(n: kettle.emitted.Nested): Int = n match {\n" +
                "    case a: kettle.emitted.LeafA      => 0\n" +
                "    case o: kettle.emitted.OtherChild => 2\n" +
                "  }\n}\n"
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out3"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        // If this ever measures success == true, that is a REAL FINDING about the emitted @Child metadata
        // (it would mean the intermediate node's own descent silently didn't fire) -- never a reason to
        // weaken this assertion.
        assertFalse(
            ok.success,
            "expected a root match expanding the intermediate node but omitting LeafB to fail under -Werror:\n" +
                ok.output,
        )
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    @Test
    fun `the multi-level TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = writeHierarchy(tmp)
        val bad =
            ScalaOracle.compile(
                mapOf(
                    "D.scala" to
                        "package kettle.consumer.bad\n\nobject D {\n" +
                        "  def f(n: kettle.emitted.Nested): Int = n match {\n" +
                        "    case x: kettle.emitted.NeverDeclaredLeaf => 0\n" +
                        "  }\n}\n",
                ),
                tmp.resolve("out4"),
                extraClasspath = listOf(dep),
            )
        assertFalse(bad.success, "a leaf the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    /**
     * Writes the two-level hierarchy (`Nested` root / `NestedChild` intermediate / `OtherChild`, `LeafA`,
     * `LeafB` leaves) into one shared output directory, one `Scala3SourceUnit` per member, and returns that
     * directory.
     */
    private fun writeHierarchy(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        listOf(
            NESTED_UNIT,
            NESTED_CHILD_UNIT,
            OTHER_CHILD_UNIT,
            LEAF_A_UNIT,
            LEAF_B_UNIT,
        ).forEach { Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true) }
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        val INT = Scala3TypeRef("scala", "Int")

        val NESTED = Scala3TypeRef(PKG, "Nested")
        val NESTED_CHILD = Scala3TypeRef(PKG, "NestedChild")
        val OTHER_CHILD = Scala3TypeRef(PKG, "OtherChild")
        val LEAF_A = Scala3TypeRef(PKG, "LeafA")
        val LEAF_B = Scala3TypeRef(PKG, "LeafB")

        // ---- Nested (sealed trait root): children NestedChild (itself sealed) and OtherChild --------

        val NESTED_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Nested",
                isTrait = true,
                traitParents = listOf(Scala3TypeRef.OBJECT),
                isSealed = true,
                annotations =
                    listOf(
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = NESTED_CHILD),
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = OTHER_CHILD),
                    ),
            )
        val NESTED_UNIT = Scala3SourceUnit(PKG, "Nested", classDef = NESTED_CLASS)

        // NestedChild is BOTH a child of Nested AND itself sealed with its own direct-children-only
        // @Child list (LeafA, LeafB) -- exactly as 05-01 measured on real scalac. Nothing in Nested
        // mentions LeafA/LeafB; the linkage to the leaves runs entirely through NestedChild's own
        // annotations.
        val NESTED_CHILD_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "NestedChild",
                isTrait = true,
                traitParents = listOf(Scala3TypeRef.OBJECT, NESTED),
                isSealed = true,
                annotations =
                    listOf(
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = LEAF_A),
                        Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = LEAF_B),
                    ),
            )
        val NESTED_CHILD_UNIT = Scala3SourceUnit(PKG, "NestedChild", classDef = NESTED_CHILD_CLASS)

        val OTHER_CHILD_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "OtherChild",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, NESTED),
                isCase = true,
                ctorParams = listOf(Scala3Param("y", INT)),
                caseAccessors = listOf(Scala3ValDef("y", INT)),
            )
        val OTHER_CHILD_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "OtherChild",
                methods =
                    listOf(
                        Scala3DefDef("apply", OTHER_CHILD, params = listOf(Scala3Param("y", INT))),
                        Scala3DefDef("unapply", OTHER_CHILD, params = listOf(Scala3Param($$"x$1", OTHER_CHILD))),
                    ),
            )
        val OTHER_CHILD_UNIT = Scala3SourceUnit(PKG, "OtherChild", OTHER_CHILD_CLASS, OTHER_CHILD_OBJECT)

        val LEAF_A_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "LeafA",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, NESTED_CHILD),
                isCase = true,
                ctorParams = listOf(Scala3Param("a", INT)),
                caseAccessors = listOf(Scala3ValDef("a", INT)),
            )
        val LEAF_A_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "LeafA",
                methods =
                    listOf(
                        Scala3DefDef("apply", LEAF_A, params = listOf(Scala3Param("a", INT))),
                        Scala3DefDef("unapply", LEAF_A, params = listOf(Scala3Param($$"x$1", LEAF_A))),
                    ),
            )
        val LEAF_A_UNIT = Scala3SourceUnit(PKG, "LeafA", LEAF_A_CLASS, LEAF_A_OBJECT)

        val LEAF_B_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "LeafB",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, NESTED_CHILD),
                isCase = true,
                ctorParams = listOf(Scala3Param("b", INT)),
                caseAccessors = listOf(Scala3ValDef("b", INT)),
            )
        val LEAF_B_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "LeafB",
                methods =
                    listOf(
                        Scala3DefDef("apply", LEAF_B, params = listOf(Scala3Param("b", INT))),
                        Scala3DefDef("unapply", LEAF_B, params = listOf(Scala3Param($$"x$1", LEAF_B))),
                    ),
            )
        val LEAF_B_UNIT = Scala3SourceUnit(PKG, "LeafB", LEAF_B_CLASS, LEAF_B_OBJECT)
    }
}
