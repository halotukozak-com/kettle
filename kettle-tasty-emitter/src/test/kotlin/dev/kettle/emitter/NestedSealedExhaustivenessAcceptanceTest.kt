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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import dev.kettle.util.Name

/**
 * Proves, at the hand-built-fixture rung, that a Scala 3 `match` over a multi-level Kettle-emitted
 * sealed hierarchy is exhaustiveness-checked correctly at EVERY level, not just the root. Real Kotlin
 * source driving the mapper/pickler end to end is a separate, real-source acceptance rung's job -- this
 * proves nothing about real Kotlin, only about the TASTY shape `Scala3TreePickler` already emits once
 * hand-assembled into a multi-level `Scala3SourceUnit` graph.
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
 * (`javap`-verified) -- unlike enums, no runtime backing is needed for
 * any of these tests to be meaningful; every assertion here is about real scalac's typechecking/exhaustivity
 * pass over Kettle-emitted TASTY, never about executing emitted bytecode.
 */
class NestedSealedExhaustivenessAcceptanceTest {
    @Test
    fun `a root match covering only the intermediate node is exhaustive`(
        @TempDir tmp: Path,
    ) {
        val dep = writeHierarchy(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              def f(n: kettle.emitted.Nested): Int = n match {
                case c: kettle.emitted.NestedChild => 0
                case o: kettle.emitted.OtherChild  => 1
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out1"),
            extraClasspath = [dep],
            options = ["-Werror"],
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
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              def f(n: kettle.emitted.Nested): Int = n match {
                case a: kettle.emitted.LeafA      => 0
                case b: kettle.emitted.LeafB      => 1
                case o: kettle.emitted.OtherChild => 2
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
            options = ["-Werror"],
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
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              def f(n: kettle.emitted.Nested): Int = n match {
                case a: kettle.emitted.LeafA      => 0
                case o: kettle.emitted.OtherChild => 2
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
        val bad = ScalaOracle.compile(
            mapOf(
                "D.scala" to
                    //language=Scala
                    """
                    package kettle.consumer.bad

                    object D {
                      def f(n: kettle.emitted.Nested): Int = n match {
                        case x: kettle.emitted.NeverDeclaredLeaf => 0
                      }
                    }
                    """.trimIndent(),
            ),
            tmp.resolve("out4"),
            extraClasspath = [dep],
        )
        assertFalse(bad.success, "a leaf the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `a match over the intermediate node itself is exhaustive`(
        @TempDir tmp: Path,
    ) {
        val dep = writeHierarchy(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              def f(n: kettle.emitted.NestedChild): Int = n match {
                case a: kettle.emitted.LeafA => 0
                case b: kettle.emitted.LeafB => 1
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out5"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        assertTrue(
            ok.success,
            "scalac rejected an exhaustive match over the intermediate node itself under -Werror:\n" + ok.output,
        )
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
    }

    @Test
    fun `a non-exhaustive match over the intermediate node itself is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeHierarchy(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              def f(n: kettle.emitted.NestedChild): Int = n match {
                case a: kettle.emitted.LeafA => 0
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out6"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // Tests 5 and 6 are a pair; neither is meaningful alone -- 5 proves NestedChild is
        // exhaustiveness-checked in its own right, 6 proves that check is genuinely live, not vacuous.
        assertFalse(
            ok.success,
            "expected a match over the intermediate node missing the LeafB branch to fail under -Werror:\n" +
                ok.output,
        )
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    /**
     * Scala's `sealed` is NOT transitive --
     * a two-level result must not be assumed to generalize to arbitrary depth. `L1`/`L2`/`L3` below are a
     * THREE-level hierarchy in their own package (`kettle.emitted.deep`) built purely to verify that claim
     * recursively rather than inferring it from the two-level `Nested` hierarchy above.
     */
    @Test
    fun `exhaustiveness descends three levels`(
        @TempDir tmp: Path,
    ) {
        val dep = writeDeepHierarchy(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              def f(n: kettle.emitted.deep.L1): Int = n match {
                case x: kettle.emitted.deep.XLeaf => 0
                case y: kettle.emitted.deep.YLeaf => 1
                case z: kettle.emitted.deep.ZLeaf => 2
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out7"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // Fully expanded, no intermediate-type branches: this can only hold if BOTH L2's and L3's own
        // @Child lists were read while checking a match typed over L1, two and three levels up
        // respectively.
        assertTrue(
            ok.success,
            "scalac rejected a fully-expanded three-level-deep match under -Werror:\n" + ok.output,
        )
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
    }

    @Test
    fun `omitting the deepest leaf three levels down is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeDeepHierarchy(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              def f(n: kettle.emitted.deep.L1): Int = n match {
                case x: kettle.emitted.deep.XLeaf => 0
                case y: kettle.emitted.deep.YLeaf => 1
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out8"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // If this ever measures success == true, that is a REAL FINDING about the emitted metadata --
        // never a reason to weaken this assertion.
        assertFalse(
            ok.success,
            "expected a match omitting the deepest leaf (ZLeaf) to fail under -Werror:\n" + ok.output,
        )
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    /**
     * Writes the two-level hierarchy (`Nested` root / `NestedChild` intermediate / `OtherChild`, `LeafA`,
     * `LeafB` leaves) into one shared output directory, one `Scala3SourceUnit` per member, and returns that
     * directory.
     */
    private fun writeHierarchy(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        [
            NESTED_UNIT,
            NESTED_CHILD_UNIT,
            OTHER_CHILD_UNIT,
            LEAF_A_UNIT,
            LEAF_B_UNIT,
        ].forEach { Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true) }
        return outDir
    }

    /**
     * Writes the three-level hierarchy (`L1` root / `L2` intermediate / `L3` deepest intermediate /
     * `XLeaf`, `YLeaf`, `ZLeaf` leaves), all in package `kettle.emitted.deep` so it cannot interfere with
     * the two-level `kettle.emitted` hierarchy above, into one shared output directory, and returns that
     * directory.
     */
    private fun writeDeepHierarchy(tmp: Path): Path {
        val outDir = tmp.resolve("deepDep")
        [
            L1_UNIT,
            L2_UNIT,
            L3_UNIT,
            X_LEAF_UNIT,
            Y_LEAF_UNIT,
            Z_LEAF_UNIT,
        ].forEach { Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true) }
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        val NESTED = Scala3TypeRef(PKG, Name("Nested"))
        val NESTED_CHILD = Scala3TypeRef(PKG, Name("NestedChild"))
        val OTHER_CHILD = Scala3TypeRef(PKG, Name("OtherChild"))
        val LEAF_A = Scala3TypeRef(PKG, Name("LeafA"))
        val LEAF_B = Scala3TypeRef(PKG, Name("LeafB"))

        // ---- Nested (sealed trait root): children NestedChild (itself sealed) and OtherChild --------

        val NESTED_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("Nested"),
            kind = Scala3Trait,
            traitParents = [Scala3TypeRef.OBJECT],
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TypeArg(NESTED_CHILD)),
                Scala3Annotation(argument = TypeArg(OTHER_CHILD)),
            ],
        )
        val NESTED_UNIT = Scala3SourceUnit(PKG, Name("Nested"), classDef = NESTED_CLASS)

        // NestedChild is BOTH a child of Nested AND itself sealed with its own direct-children-only
        // @Child list (LeafA, LeafB) -- exactly as 05-01 measured on real scalac. Nothing in Nested
        // mentions LeafA/LeafB; the linkage to the leaves runs entirely through NestedChild's own
        // annotations.
        val NESTED_CHILD_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("NestedChild"),
            kind = Scala3Trait,
            traitParents = [Scala3TypeRef.OBJECT, NESTED],
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TypeArg(LEAF_A)),
                Scala3Annotation(argument = TypeArg(LEAF_B)),
            ],
        )
        val NESTED_CHILD_UNIT = Scala3SourceUnit(PKG, Name("NestedChild"), classDef = NESTED_CHILD_CLASS)

        val OTHER_CHILD_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("OtherChild"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, NESTED],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("y"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(Name("y"), Scala3TypeRef.INT)],
        )
        val OTHER_CHILD_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = Name("OtherChild"),
            methods = [
                Scala3DefDef(Name("apply"), OTHER_CHILD, params = [Scala3Param(Name("y"), Scala3TypeRef.INT)]),
                Scala3DefDef(Name("unapply"), OTHER_CHILD, params = [Scala3Param(Name($$"x$1"), OTHER_CHILD)]),
            ],
        )
        val OTHER_CHILD_UNIT = Scala3SourceUnit(PKG, Name("OtherChild"), OTHER_CHILD_CLASS, OTHER_CHILD_OBJECT)

        val LEAF_A_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("LeafA"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, NESTED_CHILD],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("a"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(Name("a"), Scala3TypeRef.INT)],
        )
        val LEAF_A_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = Name("LeafA"),
            methods = [
                Scala3DefDef(Name("apply"), LEAF_A, params = [Scala3Param(Name("a"), Scala3TypeRef.INT)]),
                Scala3DefDef(Name("unapply"), LEAF_A, params = [Scala3Param(Name($$"x$1"), LEAF_A)]),
            ],
        )
        val LEAF_A_UNIT = Scala3SourceUnit(PKG, Name("LeafA"), LEAF_A_CLASS, LEAF_A_OBJECT)

        val LEAF_B_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("LeafB"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, NESTED_CHILD],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("b"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(Name("b"), Scala3TypeRef.INT)],
        )
        val LEAF_B_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = Name("LeafB"),
            methods = [
                Scala3DefDef(Name("apply"), LEAF_B, params = [Scala3Param(Name("b"), Scala3TypeRef.INT)]),
                Scala3DefDef(Name("unapply"), LEAF_B, params = [Scala3Param(Name($$"x$1"), LEAF_B)]),
            ],
        )
        val LEAF_B_UNIT = Scala3SourceUnit(PKG, Name("LeafB"), LEAF_B_CLASS, LEAF_B_OBJECT)

        // ---- deep hierarchy: L1 (root) / L2 (intermediate) / L3 (deepest intermediate) / XLeaf, -------
        // ---- YLeaf, ZLeaf (leaves), three levels of sealed nesting -----------------------------------

        const val DEEP_PKG = "kettle.emitted.deep"

        val L1 = Scala3TypeRef(DEEP_PKG, Name("L1"))
        val L2 = Scala3TypeRef(DEEP_PKG, Name("L2"))
        val L3 = Scala3TypeRef(DEEP_PKG, Name("L3"))
        val X_LEAF = Scala3TypeRef(DEEP_PKG, Name("XLeaf"))
        val Y_LEAF = Scala3TypeRef(DEEP_PKG, Name("YLeaf"))
        val Z_LEAF = Scala3TypeRef(DEEP_PKG, Name("ZLeaf"))

        val L1_CLASS = Scala3ClassDef(
            packageName = DEEP_PKG,
            simpleName = Name("L1"),
            kind = Scala3Trait,
            traitParents = [Scala3TypeRef.OBJECT],
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TypeArg(L2)),
                Scala3Annotation(argument = TypeArg(X_LEAF)),
            ],
        )
        val L1_UNIT = Scala3SourceUnit(DEEP_PKG, Name("L1"), classDef = L1_CLASS)

        val L2_CLASS = Scala3ClassDef(
            packageName = DEEP_PKG,
            simpleName = Name("L2"),
            kind = Scala3Trait,
            traitParents = [Scala3TypeRef.OBJECT, L1],
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TypeArg(L3)),
                Scala3Annotation(argument = TypeArg(Y_LEAF)),
            ],
        )
        val L2_UNIT = Scala3SourceUnit(DEEP_PKG, Name("L2"), classDef = L2_CLASS)

        val L3_CLASS = Scala3ClassDef(
            packageName = DEEP_PKG,
            simpleName = Name("L3"),
            kind = Scala3Trait,
            traitParents = [Scala3TypeRef.OBJECT, L2],
            isSealed = true,
            annotations = [Scala3Annotation(argument = TypeArg(Z_LEAF))],
        )
        val L3_UNIT = Scala3SourceUnit(DEEP_PKG, Name("L3"), classDef = L3_CLASS)

        val X_LEAF_CLASS = Scala3ClassDef(
            packageName = DEEP_PKG,
            simpleName = Name("XLeaf"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, L1],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("x"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
        )
        val X_LEAF_OBJECT = Scala3ObjectDef(
            packageName = DEEP_PKG,
            simpleName = Name("XLeaf"),
            methods = [
                Scala3DefDef(Name("apply"), X_LEAF, params = [Scala3Param(Name("x"), Scala3TypeRef.INT)]),
                Scala3DefDef(Name("unapply"), X_LEAF, params = [Scala3Param(Name($$"x$1"), X_LEAF)]),
            ],
        )
        val X_LEAF_UNIT = Scala3SourceUnit(DEEP_PKG, Name("XLeaf"), X_LEAF_CLASS, X_LEAF_OBJECT)

        val Y_LEAF_CLASS = Scala3ClassDef(
            packageName = DEEP_PKG,
            simpleName = Name("YLeaf"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, L2],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("y"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(Name("y"), Scala3TypeRef.INT)],
        )
        val Y_LEAF_OBJECT = Scala3ObjectDef(
            packageName = DEEP_PKG,
            simpleName = Name("YLeaf"),
            methods = [
                Scala3DefDef(Name("apply"), Y_LEAF, params = [Scala3Param(Name("y"), Scala3TypeRef.INT)]),
                Scala3DefDef(Name("unapply"), Y_LEAF, params = [Scala3Param(Name($$"x$1"), Y_LEAF)]),
            ],
        )
        val Y_LEAF_UNIT = Scala3SourceUnit(DEEP_PKG, Name("YLeaf"), Y_LEAF_CLASS, Y_LEAF_OBJECT)

        val Z_LEAF_CLASS = Scala3ClassDef(
            packageName = DEEP_PKG,
            simpleName = Name("ZLeaf"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE, L3],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("z"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(Name("z"), Scala3TypeRef.INT)],
        )
        val Z_LEAF_OBJECT = Scala3ObjectDef(
            packageName = DEEP_PKG,
            simpleName = Name("ZLeaf"),
            methods = [
                Scala3DefDef(Name("apply"), Z_LEAF, params = [Scala3Param(Name("z"), Scala3TypeRef.INT)]),
                Scala3DefDef(Name("unapply"), Z_LEAF, params = [Scala3Param(Name($$"x$1"), Z_LEAF)]),
            ],
        )
        val Z_LEAF_UNIT = Scala3SourceUnit(DEEP_PKG, Name("ZLeaf"), Z_LEAF_CLASS, Z_LEAF_OBJECT)
    }
}
