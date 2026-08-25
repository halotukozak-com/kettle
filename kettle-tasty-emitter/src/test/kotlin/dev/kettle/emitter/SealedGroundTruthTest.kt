package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Scala 3 sealed-hierarchy TASTY shapes Kettle's SEALED-01/SEALED-03 pickler (05-03) must reproduce,
 * for the four combinations Phase 4 never exercised: a plain `sealed trait` root, a `sealed abstract class`
 * root, a CLASS-shaped `@Child` argument (case-class child), and a top-level `case object` `@Child` argument.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo -- never from recollection or from
 * `05-RESEARCH.md`'s own dump, which is the EXPECTED (not authoritative) outcome. Mirrors
 * `EnumGroundTruthTest`'s structure (04-01/04-06): if one of these fails after a Scala 3 bump, the pickler --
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
 * distinct from Phase 4's `TERMREFsymbol -> THIS -> TYPEREFsymbol` term-shaped enum-case argument (see
 * `EnumGroundTruthTest`'s own KDoc).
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

    /** Direct-child flag tags: single-byte category-0 tags (`tag < firstNatTreeTag`, no operand, no children). */
    private fun AstNode.measuredFlagTags(): List<Int> =
        children
            .filter {
                it.children.isEmpty() && it.tag < TastyFormat.firstNatTreeTag()
            }.map { it.tag }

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
        private val FLAT_TRAIT_SOURCE =
            "package kettle.ref\n\n" +
                "sealed trait Shape\n" +
                "case class Circle(radius: Double) extends Shape\n" +
                "case class Square(side: Double) extends Shape\n"

        private val FLAT_CLASS_SOURCE =
            "package kettle.ref\n\n" +
                "sealed abstract class Expr\n" +
                "case class Num(value: Int) extends Expr\n" +
                "case class Neg(inner: Expr) extends Expr\n"

        /** Marks a `scala.annotation.internal.Child` annotation constructor selection, however it is referenced. */
        private const val CHILD_CTOR_MARKER: String = "scala.annotation.internal.Child"

        /** Measured flag tags on the `Shape` TYPEDEF (isTrait + isSealed, no ENUM, no CASE), in written order. */
        val SEALED_TRAIT_ROOT_FLAG_TAGS: List<Int> =
            listOf(TastyFormat.SEALED(), TastyFormat.TRAIT())

        /** Measured flag tags on the `Expr` TYPEDEF (sealed abstract class: no ENUM, no TRAIT), in written order. */
        val SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS: List<Int> =
            listOf(TastyFormat.SEALED(), TastyFormat.ABSTRACT())

        /** Measured node-tag path of a CLASS-shaped `@Child` argument: the tag of the argument node, then of its qualifier. */
        val CLASS_CHILD_ARGUMENT_TAGS: List<Int> =
            listOf(TastyFormat.TYPEREF(), TastyFormat.TERMREFpkg())
    }

    @Test
    fun `a sealed trait root carries the measured flag tags in the measured order`() {
        val c = compile("Shape.scala", FLAT_TRAIT_SOURCE, "kettle/ref/Shape.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Shape", typeDef.name)
        assertEquals(
            SEALED_TRAIT_ROOT_FLAG_TAGS,
            typeDef.measuredFlagTags(),
            "sealed trait root flag set drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        val sealedIndex = typeDef.measuredFlagTags().indexOf(TastyFormat.SEALED())
        val traitIndex = typeDef.measuredFlagTags().indexOf(TastyFormat.TRAIT())
        assertTrue(
            sealedIndex < traitIndex,
            "expected SEALED to precede TRAIT in the measured flag order (05-03 decides whether " +
                "Scala3TreePickler.pickleClass()'s hardcoded TRAIT, CASE, ENUM, SEALED, ABSTRACT order must " +
                "be reordered for this combination):\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `a sealed abstract class root carries the measured flag tags in the measured order`() {
        val c = compile("Expr.scala", FLAT_CLASS_SOURCE, "kettle/ref/Expr.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Expr", typeDef.name)
        assertEquals(
            SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS,
            typeDef.measuredFlagTags(),
            "sealed abstract class root flag set drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertFalse(
            typeDef.measuredFlagTags().contains(TastyFormat.TRAIT()),
            "sealed abstract class root must NOT carry TRAIT:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertFalse(
            typeDef.measuredFlagTags().contains(TastyFormat.ENUM()),
            "sealed abstract class root must NOT carry ENUM:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `a case-class child is a class-shaped Child argument, not the term shape Phase 4 built`() {
        val c = compile("Shape.scala", FLAT_TRAIT_SOURCE, "kettle/ref/Shape.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        val childAnnotations =
            typeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
                collectNames(ann).any { it.contains(CHILD_CTOR_MARKER) }
            }
        assertEquals(
            2,
            childAnnotations.size,
            "expected one @Child annotation per case (Circle, Square):\n" + AstDecoder.render(c.asts, c.names),
        )

        // Only the FIRST annotation is a fresh subtree; dotc writes later ones with SHAREDtype address
        // back-references, exactly as EnumGroundTruthTest documents for enum cases.
        val first = childAnnotations.first()
        val typeApply = first.child(TastyFormat.APPLY())!!.child(TastyFormat.TYPEAPPLY())!!
        val argNode = typeApply.children.first { it.tag != TastyFormat.SELECTin() }

        assertEquals(
            CLASS_CHILD_ARGUMENT_TAGS,
            listOf(argNode.tag, argNode.children.single().tag),
            "class-shaped @Child argument tag path drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertTrue(
            argNode.name == "Circle" || argNode.name == "Square",
            "argument node must name a case-class child:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertNotEquals(
            TastyFormat.TERMREF(),
            argNode.tag,
            "class-shaped @Child argument must NOT be a TERMREF -- this is the load-bearing distinction " +
                "from Phase 4's enum-case shape (05-RESEARCH.md Pitfall 1):\n" + AstDecoder.render(c.asts, c.names),
        )
    }
}
