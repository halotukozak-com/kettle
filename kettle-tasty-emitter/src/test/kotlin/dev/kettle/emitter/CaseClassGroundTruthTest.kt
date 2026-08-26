package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Scala 3 case-class TASTY shape Kettle's DATA-01 pickler (04-04) must reproduce.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo — never from recollection
 * or from `-Yprint-tasty` (broken for multi-field case classes on 3.8.4, see 04-RESEARCH.md Pitfall 2).
 * Mirrors `Scala3ShapeGroundTruthTest`'s structure (03-01): if one of these fails after a Scala 3 bump,
 * the pickler — not the test — is what has to change.
 */
class CaseClassGroundTruthTest {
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
        val out = Files.createTempDirectory("kettle-case-class-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

    companion object {
        //language=Scala
        private val POINT_SOURCE =
            """
            package kettle.ref

            case class Point(x: Int, y: Int)

            """.trimIndent()

        //language=Scala
        private val EMPTY_SOURCE =
            """
            package kettle.ref

            case class Empty()

            """.trimIndent()

        /**
         * Measured flag tag list on the `x` case-accessor field of `case class Point(x: Int, y: Int)`.
         * Real scalac (3.8.4) does NOT pickle the case-accessor field as a `VALDEF` in the template body
         * as originally assumed — it is a `PARAM` node written directly as a `TEMPLATE` child (sibling of
         * the primary constructor `DEFDEF`, not nested inside it), carrying exactly one extra flag beyond
         * its type. There is no `PARAMaccessor` accessor on `TastyFormat` (confirmed absent,
         * javap-verified) — `CASEaccessor` is the whole set, hardcoded so a future compiler change breaks
         * this test rather than silently drifting.
         */
        val CASE_ACCESSOR_FLAG_TAGS: List<Int> =
            listOf(
                TastyFormat.CASEaccessor(),
            )

        /**
         * Exact package+simple name the decoder reports for the `Serializable` parent. 04-RESEARCH.md
         * renders this as `scala._root_.Serializable`; recorded here as what the decode actually shows.
         * The node carrying it is a `SELECTtpt` (`scala.Serializable` selected via `_root_`/`scala`), not
         * an `IDENTtpt` as originally assumed — `Product`/`Serializable` are referenced by full path, not
         * as a bare imported name.
         */
        const val SERIALIZABLE_PARENT_DOTTED_NAME: String = "Serializable"

        /**
         * Compiler-internal synthetic member names to exclude from the "synthetic member inventory"
         * measurement. Real scalac emits two zero-arg `DEFDEF`s named `<tag11>` (an
         * `@uncheckedVariance`-annotated type tag, no params, `SYNTHETIC`) supporting the `_1`/`_2`
         * Product-element accessors' variance-safe casts — an implementation-detail artifact of dotc's
         * own numbered `NameKinds` counter, not a named, semantically-meaningful member of the
         * Product/Mirror surface Kettle's pickler (04-04) needs to reproduce. Matched by pattern since the
         * exact number is allocated per-compile and is not guaranteed stable across sources or versions.
         */
        private val COMPILER_INTERNAL_TAG_NAME: Regex = Regex("^<tag\\d+>$")
    }

    @Test
    fun `a case class TYPEDEF carries the CASE flag and Product plus Serializable parents`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Point", typeDef.name)
        assertTrue(typeDef.hasFlag(TastyFormat.CASE()), "CASE flag missing:\n" + AstDecoder.render(c.asts, c.names))

        val template = typeDef.child(TastyFormat.TEMPLATE())!!
        // Measured: Product/Serializable are written as SELECTtpt (fully-qualified path selection), not
        // IDENTtpt (bare name) as originally assumed.
        val parentNames =
            template.children.filter { it.tag == TastyFormat.APPLY() || it.tag == TastyFormat.SELECTtpt() }
        assertTrue(
            parentNames.isNotEmpty() && parentNames.first().tag == TastyFormat.APPLY(),
            "first parent must be the Object constructor APPLY:\n" + AstDecoder.render(c.asts, c.names),
        )
        val selecttptParents = template.childrenWith(TastyFormat.SELECTtpt())
        val parentSimpleNames = selecttptParents.mapNotNull { it.name }
        assertTrue(
            parentSimpleNames.any { it == "Product" },
            "Product parent missing:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertTrue(
            parentSimpleNames.any { it.endsWith(SERIALIZABLE_PARENT_DOTTED_NAME) },
            "Serializable parent missing:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `case class constructor parameters are PARAM children of the primary constructor DEFDEF`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val ctor = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "<init>" }
        val params = ctor.childrenWith(TastyFormat.PARAM())
        assertEquals(
            listOf("x", "y"),
            params.map { it.name },
            "constructor param order:\n" + AstDecoder.render(c.asts, c.names),
        )
        // Measured: the primary constructor's own PARAM nodes type themselves via IDENTtpt (an
        // unresolved-by-symbol, name-only type reference), not TYPEREF as originally assumed. The
        // already-resolved case-accessor field PARAMs (Test 3) use TYPEREF/SHAREDtype instead — the two
        // param lists are pickled differently even though they describe the same `x`/`y`.
        params.forEach { p ->
            val identtpt = p.child(TastyFormat.IDENTtpt())
            assertNotNull(identtpt, "each PARAM must have an IDENTtpt type:\n" + AstDecoder.render(c.asts, c.names))
            assertEquals("Int", identtpt!!.name)
        }
        assertFalse(
            ctor.hasFlag(TastyFormat.EMPTYCLAUSE()),
            "primary constructor with real params must not carry EMPTYCLAUSE:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `each constructor parameter also appears as a case-accessor PARAM directly in the TEMPLATE, with measured flags`() {
        // Measured: real scalac does NOT re-declare x/y as VALDEFs in the class body. It writes them as
        // PARAM nodes that are direct TEMPLATE children (siblings of the primary constructor DEFDEF, not
        // nested inside it) — the same tag category as a constructor formal, distinguished only by the
        // CASEaccessor flag. This is the case-accessor field Kettle's pickler (04-04) must reproduce.
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val fieldNames = setOf("x", "y")
        val fieldParams = template.childrenWith(TastyFormat.PARAM()).filter { it.name in fieldNames }
        assertEquals(
            2,
            fieldParams.size,
            "expected x and y case-accessor PARAMs directly in TEMPLATE:\n" + AstDecoder.render(c.asts, c.names),
        )

        val xParam = fieldParams.single { it.name == "x" }
        assertTrue(
            xParam.hasFlag(TastyFormat.CASEaccessor()),
            "case-accessor PARAM must carry CASEaccessor:\n" + AstDecoder.render(c.asts, c.names),
        )
        val measuredFlags =
            xParam.children.map { it.tag }.filter { it != TastyFormat.TYPEREF() && it != TastyFormat.SHAREDtype() }
        assertEquals(
            CASE_ACCESSOR_FLAG_TAGS,
            measuredFlags,
            "case-accessor flag set drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `the synthetic member inventory is exactly the ten members dotc synthesises`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        // Measured: two additional zero-arg DEFDEFs named `<tag11>` are also present (dotc's own
        // compiler-internal `@uncheckedVariance` cast support for `_1`/`_2`) — excluded by name pattern,
        // see COMPILER_INTERNAL_TAG_NAME kdoc.
        val defDefNames =
            template
                .childrenWith(TastyFormat.DEFDEF())
                .mapNotNull { it.name }
                .filter { it != "<init>" && !COMPILER_INTERNAL_TAG_NAME.matches(it) }
                .toSet()
        val expected =
            setOf(
                "hashCode",
                "equals",
                "toString",
                "canEqual",
                "productArity",
                "productPrefix",
                "productElement",
                "productElementName",
                "copy",
                "_1",
                "_2",
            )
        assertEquals(
            expected,
            defDefNames,
            "synthetic member inventory drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `the companion module declares apply, unapply and the Mirror Product surface`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val valDef = c.root.childrenWith(TastyFormat.VALDEF()).single { it.name == "Point" }
        assertTrue(valDef.hasFlag(TastyFormat.OBJECT()), "companion VALDEF must carry OBJECT flag")
        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Point\$" }
        assertTrue(moduleClass.hasFlag(TastyFormat.OBJECT()))
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        val defDefNames = moduleTemplate.childrenWith(TastyFormat.DEFDEF()).mapNotNull { it.name }.toSet()
        listOf("apply", "unapply", "fromProduct", "toString", "writeReplace").forEach {
            assertTrue(it in defDefNames, "missing companion member $it:\n" + AstDecoder.render(c.asts, c.names))
        }
        val typeDefNames = moduleTemplate.childrenWith(TastyFormat.TYPEDEF()).mapNotNull { it.name }
        assertTrue(
            "MirroredMonoType" in typeDefNames,
            "missing MirroredMonoType type alias:\n" + AstDecoder.render(c.asts, c.names),
        )
        val renderedParents = AstDecoder.render(c.asts, c.names)
        assertTrue(renderedParents.contains("Mirror"), "companion parents must reference Mirror:\n$renderedParents")
        assertTrue(renderedParents.contains("Product"), "companion parents must reference Product:\n$renderedParents")
    }

    @Test
    fun `unapply is the identity shape, not Option-wrapping`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Point\$" }
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        val unapply = moduleTemplate.childrenWith(TastyFormat.DEFDEF()).single { it.name == "unapply" }
        val params = unapply.childrenWith(TastyFormat.PARAM())
        assertEquals(1, params.size, "unapply must have exactly one PARAM:\n" + AstDecoder.render(c.asts, c.names))
        // Measured: unapply's result type is a SHAREDtype back-reference (dotc reuses the already-written
        // Point type node rather than re-emitting a fresh TYPEREF), not a literal TYPEREF as originally
        // assumed. AstDecoder does not resolve SHAREDtype's byte-address back-reference to the node it
        // points at (test-only instrument, no address bookkeeping needed elsewhere in this codebase), so
        // the strongest available check is the tag itself plus the negative Option-name assertion below.
        val resultType = unapply.children.getOrNull(params.size)
        assertNotNull(resultType, "unapply must have a result type node:\n" + AstDecoder.render(c.asts, c.names))
        assertEquals(
            TastyFormat.SHAREDtype(),
            resultType!!.tag,
            "unapply result type must be a SHAREDtype back-reference to the already-written Point type:\n" +
                AstDecoder.render(c.asts, c.names),
        )

        // Explicit negative assertion: unapply must NOT name Option anywhere in its own subtree.
        fun collectNames(
            node: AstNode,
            into: MutableList<String>,
        ) {
            node.name?.let { into += it }
            node.children.forEach { collectNames(it, into) }
        }

        val names = mutableListOf<String>()
        collectNames(unapply, names)
        assertFalse(
            names.any { it == "Option" },
            "unapply must not name Option:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `copy parameters carry HASDEFAULT`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val copy = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "copy" }
        val params = copy.childrenWith(TastyFormat.PARAM())
        assertEquals(2, params.size)
        params.forEach { p ->
            assertTrue(
                p.hasFlag(TastyFormat.HASDEFAULT()),
                "copy param ${p.name} must carry HASDEFAULT:\n" + AstDecoder.render(c.asts, c.names),
            )
        }
    }

    @Test
    fun `the zero-field case class Empty compiles and its unapply always returns the true singleton`() {
        // Measured: 04-RESEARCH.md's claim that an arity-0 unapply is parameterless and returns plain
        // Boolean does NOT hold on real scalac 3.8.4. It still takes exactly one PARAM (the scrutinee
        // instance) and its result is the literal singleton type `true.type` (SINGLETONtpt wrapping
        // TRUEconst), with a TRUEconst body — i.e. "always matches", not "returns a Boolean value".
        val c = compile("Empty.scala", EMPTY_SOURCE, "kettle/ref/Empty.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Empty", typeDef.name)
        assertTrue(typeDef.hasFlag(TastyFormat.CASE()))
        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Empty\$" }
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        val unapply = moduleTemplate.childrenWith(TastyFormat.DEFDEF()).single { it.name == "unapply" }
        val params = unapply.childrenWith(TastyFormat.PARAM())
        assertEquals(
            1,
            params.size,
            "arity-0 unapply still takes exactly one (scrutinee) param:\n" + AstDecoder.render(c.asts, c.names),
        )
        val resultType = unapply.children.getOrNull(params.size)
        assertNotNull(resultType, "unapply must have a result type node:\n" + AstDecoder.render(c.asts, c.names))
        assertEquals(
            TastyFormat.SINGLETONtpt(),
            resultType!!.tag,
            "arity-0 unapply result type must be the true.type singleton:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertEquals(
            TastyFormat.TRUEconst(),
            resultType.child(TastyFormat.TRUEconst())?.tag,
            "SINGLETONtpt must wrap TRUEconst",
        )
        val rhs = unapply.children.getOrNull(params.size + 1)
        assertEquals(
            TastyFormat.TRUEconst(),
            rhs?.tag,
            "unapply body must be the literal true:\n" + AstDecoder.render(c.asts, c.names),
        )
    }
}
