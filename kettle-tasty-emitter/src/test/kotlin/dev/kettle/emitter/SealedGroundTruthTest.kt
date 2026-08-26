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
        //language=Scala
        private val FLAT_TRAIT_SOURCE =
            """
            package kettle.ref

            sealed trait Shape
            case class Circle(radius: Double) extends Shape
            case class Square(side: Double) extends Shape

            """.trimIndent()

        //language=Scala
        private val FLAT_CLASS_SOURCE =
            """
            package kettle.ref

            sealed abstract class Expr
            case class Num(value: Int) extends Expr
            case class Neg(inner: Expr) extends Expr

            """.trimIndent()

        //language=Scala
        private val NESTED_SOURCE =
            """
            package kettle.ref

            sealed trait Nested
            sealed trait NestedChild extends Nested
            case class NestedLeaf(x: Int) extends NestedChild
            case class OtherNestedChild(y: Int) extends Nested

            """.trimIndent()

        //language=Scala
        private val OBJECT_CHILD_SOURCE =
            """
            package kettle.ref

            sealed trait Result
            case object Loading extends Result
            case class Loaded(value: Int) extends Result

            """.trimIndent()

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

        /**
         * Measured flag tags on the INTERMEDIATE `NestedChild` TYPEDEF -- itself a subclass of `Nested` and itself
         * sealed. Expected to equal SEALED_TRAIT_ROOT_FLAG_TAGS; asserted separately so a divergence is visible
         * rather than assumed away.
         */
        val INTERMEDIATE_SEALED_FLAG_TAGS: List<Int> =
            listOf(TastyFormat.SEALED(), TastyFormat.TRAIT())

        /**
         * Measured node-tag path of the `@Child` argument for a TOP-LEVEL (non-companion) `case object` child.
         * Phase 4 measured only the COMPANION-owned enum-case term shape (TERMREFsymbol -> THIS -> TYPEREFsymbol).
         * The measured shape here is simpler: a plain by-name `TERMREF <name>`, NOT `TERMREFsymbol` -- confirming
         * a top-level object child does not need `EnumSynthesis`'s companion-owner (`THIS` + module-`TYPEREF`)
         * machinery at all. The argument's own qualifier (this constant's second entry) is `TERMREFpkg
         * <package>` in Kettle's own by-name-only pickler output (Scala3TreePickler invariant 1: no address
         * back-references), but real dotc's OWN dump reused an already-interned `TERMREFpkg` for `kettle.ref`
         * via a `SHAREDtype` address back-reference instead (because `Loaded`'s `@Child` annotation, written
         * first in source order, already interned that package ref) -- the identical `SHAREDtype`/fresh-node
         * alternation `EnumGroundTruthTest` already documents for the `values` result type's `Array` tycon.
         * The test below accepts either qualifier form (never weakening the `TERMREF` tag assertion itself)
         * and skips the by-name `.name` assertion only for the `SHAREDtype` case, per that same precedent.
         */
        val OBJECT_CHILD_ARGUMENT_TAGS: List<Int> =
            listOf(TastyFormat.TERMREF(), TastyFormat.TERMREFpkg())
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

    @Test
    fun `an intermediate sealed node carries its own sealed flags`() {
        val c = compile("Nested.scala", NESTED_SOURCE, "kettle/ref/NestedChild.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("NestedChild", typeDef.name)
        assertEquals(
            INTERMEDIATE_SEALED_FLAG_TAGS,
            typeDef.measuredFlagTags(),
            "intermediate sealed node flag set drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertEquals(
            SEALED_TRAIT_ROOT_FLAG_TAGS,
            typeDef.measuredFlagTags(),
            "an intermediate sealed node must be flagged exactly like a root -- 05-04's mapper needs no " +
                "\"is this the root?\" special case:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `an intermediate sealed node lists only its OWN direct children`() {
        val nestedChild = compile("Nested.scala", NESTED_SOURCE, "kettle/ref/NestedChild.tasty")
        val nestedChildTypeDef = nestedChild.root.child(TastyFormat.TYPEDEF())!!
        val nestedChildAnnotations =
            nestedChildTypeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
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
        val nestedAnnotations =
            nestedTypeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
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

    @Test
    fun `a top-level case object child uses a term-shaped Child argument`() {
        val c = compile("Result.scala", OBJECT_CHILD_SOURCE, "kettle/ref/Result.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        val childAnnotations =
            typeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
                collectNames(ann).any { it.contains(CHILD_CTOR_MARKER) }
            }
        assertEquals(
            2,
            childAnnotations.size,
            "expected one @Child annotation per case (Loading, Loaded):\n" + AstDecoder.render(c.asts, c.names),
        )

        val loadingAnn = childAnnotations.single { collectNames(it).contains("Loading") }
        val loadedAnn = childAnnotations.single { collectNames(it).contains("Loaded") }

        val loadingTypeApply = loadingAnn.child(TastyFormat.APPLY())!!.child(TastyFormat.TYPEAPPLY())!!
        val loadingArgNode = loadingTypeApply.children.first { it.tag != TastyFormat.SELECTin() }

        assertEquals(
            OBJECT_CHILD_ARGUMENT_TAGS.first(),
            loadingArgNode.tag,
            "top-level case object @Child argument must be term-shaped (TERMREF), not TERMREFsymbol:\n" +
                AstDecoder.render(c.asts, c.names),
        )
        val qualifierTag = loadingArgNode.children.single().tag
        assertTrue(
            qualifierTag == TastyFormat.TERMREFpkg() || qualifierTag == TastyFormat.SHAREDtype(),
            "TERMREF qualifier must be a package ref (TERMREFpkg) or dotc's own back-reference to an " +
                "already-interned one (SHAREDtype):\n" + AstDecoder.render(c.asts, c.names),
        )
        if (qualifierTag == TastyFormat.TERMREFpkg()) {
            assertEquals(
                "kettle.ref",
                loadingArgNode.children.single().name,
                "TERMREFpkg qualifier must name the kettle.ref package:\n" + AstDecoder.render(c.asts, c.names),
            )
        }

        val loadedTypeApply = loadedAnn.child(TastyFormat.APPLY())!!.child(TastyFormat.TYPEAPPLY())!!
        val loadedArgNode = loadedTypeApply.children.first { it.tag != TastyFormat.SELECTin() }
        assertNotEquals(
            loadedArgNode.tag,
            loadingArgNode.tag,
            "object child's argument tag must differ from the class child's argument tag -- exactly why " +
                "05-03 needs two annotation-argument shapes rather than one:\n" +
                AstDecoder.render(c.asts, c.names),
        )
        assertEquals(
            CLASS_CHILD_ARGUMENT_TAGS.first(),
            loadedArgNode.tag,
            "Loaded (a case class child) must still use the class-shaped argument:\n" +
                AstDecoder.render(c.asts, c.names),
        )
    }
}
