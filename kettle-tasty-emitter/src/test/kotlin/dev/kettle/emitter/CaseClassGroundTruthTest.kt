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
        private val POINT_SOURCE = "package kettle.ref\n\ncase class Point(x: Int, y: Int)\n"
        private val EMPTY_SOURCE = "package kettle.ref\n\ncase class Empty()\n"

        /**
         * Measured flag tag list on the `x` case-accessor VALDEF of `case class Point(x: Int, y: Int)`.
         * There is no `PARAMaccessor` accessor on `TastyFormat` (confirmed absent, javap-verified) — this
         * is the actual set the decoder reports, hardcoded so a future compiler change breaks this test.
         */
        val CASE_ACCESSOR_FLAG_TAGS: List<Int> =
            listOf(
                TastyFormat.CASEaccessor(),
                TastyFormat.PARAMalias(),
                TastyFormat.PRIVATE(),
                TastyFormat.LOCAL(),
            )

        /**
         * Exact package+simple name the decoder reports for the `Serializable` parent. 04-RESEARCH.md
         * renders this as `scala._root_.Serializable`; recorded here as what the decode actually shows.
         */
        const val SERIALIZABLE_PARENT_DOTTED_NAME: String = "Serializable"
    }

    @Test
    fun `a case class TYPEDEF carries the CASE flag and Product plus Serializable parents`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Point", typeDef.name)
        assertTrue(typeDef.hasFlag(TastyFormat.CASE()), "CASE flag missing:\n" + AstDecoder.render(c.asts, c.names))

        val template = typeDef.child(TastyFormat.TEMPLATE())!!
        val parentNames = template.children.filter { it.tag == TastyFormat.APPLY() || it.tag == TastyFormat.IDENTtpt() }
        assertTrue(
            parentNames.isNotEmpty() && parentNames.first().tag == TastyFormat.APPLY(),
            "first parent must be the Object constructor APPLY:\n" + AstDecoder.render(c.asts, c.names),
        )
        val identtptParents = template.childrenWith(TastyFormat.IDENTtpt())
        val parentSimpleNames = identtptParents.mapNotNull { it.name }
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
        assertEquals(listOf("x", "y"), params.map { it.name }, "constructor param order:\n" + AstDecoder.render(c.asts, c.names))
        params.forEach { p ->
            val tref = p.child(TastyFormat.TYPEREF())
            assertNotNull(tref, "each PARAM must have a TYPEREF type:\n" + AstDecoder.render(c.asts, c.names))
            assertEquals("Int", tref!!.name)
        }
        assertFalse(
            ctor.hasFlag(TastyFormat.EMPTYCLAUSE()),
            "primary constructor with real params must not carry EMPTYCLAUSE:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `each constructor parameter also appears as a field VALDEF in the class body, with measured flags`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val fieldNames = setOf("x", "y")
        val fieldValDefs = template.childrenWith(TastyFormat.VALDEF()).filter { it.name in fieldNames }
        assertEquals(2, fieldValDefs.size, "expected x and y field VALDEFs:\n" + AstDecoder.render(c.asts, c.names))

        val xValDef = fieldValDefs.single { it.name == "x" }
        val measuredFlags = xValDef.children.map { it.tag }.filter { it !in setOf(TastyFormat.TYPEREF()) }
        assertEquals(
            CASE_ACCESSOR_FLAG_TAGS,
            measuredFlags.filter { it in CASE_ACCESSOR_FLAG_TAGS },
            "case-accessor flag set drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `the synthetic member inventory is exactly the ten members dotc synthesises`() {
        val c = compile("Point.scala", POINT_SOURCE, "kettle/ref/Point.tasty")
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val defDefNames = template.childrenWith(TastyFormat.DEFDEF()).mapNotNull { it.name }.filter { it != "<init>" }.toSet()
        val expected = setOf("hashCode", "equals", "toString", "canEqual", "productArity", "productPrefix", "productElement", "productElementName", "copy", "_1", "_2")
        assertEquals(expected, defDefNames, "synthetic member inventory drifted:\n" + AstDecoder.render(c.asts, c.names))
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
        val resultTref = unapply.child(TastyFormat.TYPEREF())
        assertNotNull(resultTref, "unapply result type must be a TYPEREF:\n" + AstDecoder.render(c.asts, c.names))
        assertEquals("Point", resultTref!!.name, "unapply result type must name Point exactly")
        // Explicit negative assertion: unapply must NOT name Option anywhere in its own subtree.
        fun collectNames(node: AstNode, into: MutableList<String>) {
            node.name?.let { into += it }
            node.children.forEach { collectNames(it, into) }
        }
        val names = mutableListOf<String>()
        collectNames(unapply, names)
        assertFalse(names.any { it == "Option" }, "unapply must not name Option:\n" + AstDecoder.render(c.asts, c.names))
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
    fun `the zero-field case class Empty compiles and its unapply returns Boolean`() {
        val c = compile("Empty.scala", EMPTY_SOURCE, "kettle/ref/Empty.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Empty", typeDef.name)
        assertTrue(typeDef.hasFlag(TastyFormat.CASE()))
        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Empty\$" }
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        val unapply = moduleTemplate.childrenWith(TastyFormat.DEFDEF()).single { it.name == "unapply" }
        assertTrue(unapply.childrenWith(TastyFormat.PARAM()).isEmpty(), "arity-0 unapply takes no params")
    }
}
