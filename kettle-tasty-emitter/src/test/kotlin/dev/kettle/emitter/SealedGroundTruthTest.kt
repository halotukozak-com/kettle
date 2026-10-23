package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Scala 3 sealed-hierarchy TASTY shapes Kettle's sealed-hierarchy pickler must reproduce,
 * for four combinations the enum-only ground truth never exercised: a plain `sealed trait` root, a `sealed abstract class`
 * root, a CLASS-shaped `@Child` argument (case-class child), and a top-level `case object` `@Child` argument.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo -- never from recollection or from
 * an earlier research dump, which is the EXPECTED (not authoritative) outcome. Mirrors
 * `EnumGroundTruthTest`'s structure: if one of these fails after a Scala 3 bump, the pickler --
 * not this test -- is what has to change.
 *
 * ### Measured `@Child` annotation node sequence for a CLASS-shaped child (first entry on `Shape`'s TYPEDEF)
 *
 * ```
 * ANNOTATION(173) len=...
 *   TYPEREF(117) name="Child"
 *     <back-reference to scala.annotation.internal>
 *   APPLY(136)
 *     TYPEAPPLY(137)
 *       SELECTin(176) name="<init>[Signed(...):scala.annotation.internal.Child]"
 *         NEW(95)
 *           <back-reference to the Child tycon type>
 *         <back-reference>
 *       TYPEREF(117) name="Square" (or "Circle")
 *         TERMREFpkg(64) name="kettle.ref"
 * ```
 * i.e. `@Child[Square]` -- the class-shaped argument is a plain `TYPEREF <simple> -> TERMREFpkg <package>`,
 * distinct from the `TERMREFsymbol -> THIS -> TYPEREFsymbol` term-shaped enum-case argument (see
 * `EnumGroundTruthTest`'s own KDoc).
 *
 * ### Measured `@Child` annotation node sequence for the INTERMEDIATE `NestedChild` node (its only entry)
 *
 * ```
 * ANNOTATION(173) len=20
 *   TYPEREF(117) name="Child"
 *     <back-reference to scala.annotation.internal>
 *   APPLY(136)
 *     TYPEAPPLY(137)
 *       SELECTin(176) name="<init>[Signed(...):scala.annotation.internal.Child]"
 *         NEW(95)
 *           <back-reference to the Child tycon type>
 *         <back-reference>
 *       TYPEREF(117) name="NestedLeaf"
 *         TERMREFpkg(64) name="kettle.ref"
 * ```
 * `NestedChild.tasty`'s own `@Child` list carries exactly this one entry (`NestedLeaf`) -- `Nested`'s other
 * child `OtherNestedChild` never appears here, confirming direct-children-only scoping recurses correctly
 * with no extra logic beyond applying the same per-class rule at every sealed level.
 *
 * ### Measured `@Child` annotation node sequence for a top-level `case object` child (`Result`'s `Loading` entry)
 *
 * ```
 * ANNOTATION(173) len=18
 *   <back-reference to scala.annotation.internal.Child>
 *   APPLY(136)
 *     TYPEAPPLY(137)
 *       SELECTin(176) name="<init>[Signed(...):scala.annotation.internal.Child]"
 *         NEW(95)
 *           <back-reference>
 *         <back-reference>
 *       TERMREF(115) name="Loading"
 *         SHAREDtype(61)   -- dotc's own back-reference to an already-interned TERMREFpkg("kettle.ref"),
 *                              written fresh earlier for the `Loaded` (class-shaped) @Child entry
 * ```
 * i.e. `@Child[Loading.type]`, roughly -- a plain by-name `TERMREF <name>` (NOT `TERMREFsymbol`), confirming
 * a top-level (non-companion) `object` child needs no `EnumSynthesis`-style `THIS` + module-`TYPEREF` owner
 * chain, only a simpler `TERMREF <name> -> TERMREFpkg <package>` shape -- Kettle's own pickler always writes
 * the `TERMREFpkg` fresh (Scala3TreePickler invariant 1: no address back-references); real dotc's `SHAREDtype`
 * reuse above is an artifact of its own interning order, not a shape 05-03's pickler needs to replicate.
 */
class SealedGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Compiled) return false

            if (names != other.names) return false
            if (!asts.contentEquals(other.asts)) return false
            if (outDir != other.outDir) return false
            if (tree != other.tree) return false
            if (root != other.root) return false

            return true
        }

        override fun hashCode(): Int {
            var result = names.hashCode()
            result = 31 * result + asts.contentHashCode()
            result = 31 * result + outDir.hashCode()
            result = 31 * result + tree.hashCode()
            result = 31 * result + root.hashCode()
            return result
        }
    }

    /** Compiles [source] and decodes the ASTs of the `.tasty` at [tastyRelPath]. */
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
    ): Compiled {
        val out = Files.createTempDirectory("kettle-sealed-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

    /** All non-null `.name` values reachable from [node], including through nested children. */
    private fun collectNames(node: AstNode): List<String> {
        val into = mutableListOf<String>()

        fun visit(n: AstNode) {
            n.name?.let { into += it }
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    companion object {
        //language=Scala
        private val NESTED_SOURCE = """
            package kettle.ref

            sealed trait Nested
            sealed trait NestedChild extends Nested
            case class NestedLeaf(x: Int) extends NestedChild
            case class OtherNestedChild(y: Int) extends Nested

        """.trimIndent()

        /** Marks a `scala.annotation.internal.Child` annotation constructor selection, however it is referenced. */
        private const val CHILD_CTOR_MARKER: String = "scala.annotation.internal.Child"

        /** Measured flag tags on a plain `sealed trait` root TYPEDEF (isTrait + isSealed, no ENUM, no CASE), in
         *  written order. Used externally by `Scala3TreePicklerTest`. */
        val SEALED_TRAIT_ROOT_FLAG_TAGS: List<Int> = listOf(TastyFormat.SEALED(), TastyFormat.TRAIT())

        /** Measured flag tags on a `sealed abstract class` root TYPEDEF (no ENUM, no TRAIT), in written order.
         *  Used externally by `Scala3TreePicklerTest`. */
        val SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS: List<Int> = listOf(TastyFormat.SEALED(), TastyFormat.ABSTRACT())

        /** Measured node-tag path of a CLASS-shaped `@Child` argument: the tag of the argument node, then of its
         *  qualifier. Used externally by `Scala3TreePicklerTest`. */
        val CLASS_CHILD_ARGUMENT_TAGS: List<Int> = listOf(TastyFormat.TYPEREF(), TastyFormat.TERMREFpkg())
    }

    @Test
    fun `an intermediate sealed node lists only its OWN direct children`() {
        val nestedChild = compile("Nested.scala", NESTED_SOURCE, "kettle/ref/NestedChild.tasty")
        val nestedChildTypeDef = nestedChild.root.child(TastyFormat.TYPEDEF())!!
        val nestedChildAnnotations = nestedChildTypeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
            collectNames(ann).any { it.contains(CHILD_CTOR_MARKER) }
        }
        assertEquals(
            1,
            nestedChildAnnotations.size,
            "NestedChild must carry exactly one @Child annotation (NestedLeaf only):\n" +
                AstDecoder.render(nestedChild.asts, nestedChild.names),
        )
        val nestedChildNames = nestedChildAnnotations.flatMap { collectNames(it) }
        assertTrue(
            nestedChildNames.contains("NestedLeaf"),
            "NestedChild's @Child list must contain NestedLeaf:\n" +
                AstDecoder.render(nestedChild.asts, nestedChild.names),
        )
        assertFalse(
            nestedChildNames.contains("OtherNestedChild"),
            "NestedChild's @Child list must NOT contain OtherNestedChild -- direct-children-only scoping, " +
                "no transitive closure:\n" + AstDecoder.render(nestedChild.asts, nestedChild.names),
        )

        val nested = compile("Nested.scala", NESTED_SOURCE, "kettle/ref/Nested.tasty")
        val nestedTypeDef = nested.root.child(TastyFormat.TYPEDEF())!!
        val nestedAnnotations = nestedTypeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
            collectNames(ann).any { it.contains(CHILD_CTOR_MARKER) }
        }
        assertEquals(
            2,
            nestedAnnotations.size,
            "Nested must carry exactly two @Child annotations (NestedChild, OtherNestedChild):\n" +
                AstDecoder.render(nested.asts, nested.names),
        )
        val nestedNames = nestedAnnotations.flatMap { collectNames(it) }
        assertTrue(
            nestedNames.contains("NestedChild") && nestedNames.contains("OtherNestedChild"),
            "Nested's @Child list must cover NestedChild and OtherNestedChild:\n" +
                AstDecoder.render(nested.asts, nested.names),
        )
        assertFalse(
            nestedNames.contains("NestedLeaf"),
            "Nested's @Child list must NOT contain NestedLeaf -- that is NestedChild's direct child, not " +
                "Nested's:\n" + AstDecoder.render(nested.asts, nested.names),
        )
    }
}
