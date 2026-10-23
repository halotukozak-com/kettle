package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * The real scalac shape a Kotlin class-body `var` (row 26, `.planning/FEATURE-PARITY.md`) must reproduce.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo (`CaseClassGroundTruthTest`'s own
 * "measured, not assumed" discipline) — never from recollection. A class-body `var x: T` compiles to a
 * `MUTABLE`-flagged VALDEF (the SAME node an immutable `val` gets, just with one extra flag byte) followed,
 * as an immediate TEMPLATE sibling, by a SEPARATE synthetic `DEFDEF x_= (x$1: T): Unit` flagged both
 * `MUTABLE` and `FIELDaccessor` — the member a Scala 3 caller's own `b.x = 5` desugars to.
 */
class MutablePropertyGroundTruthTest {
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
    ): AstNode {
        val out = Files.createTempDirectory("kettle-mutable-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        val asts = layout.section("ASTs")!!.bytes
        return AstDecoder.decode(asts, layout.names).single()
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

    private companion object {
        //language=Scala
        const val BOX_SOURCE = """
            package kettle.ref

            class Box:
              var x: Int = 0
            """

        //language=Scala
        const val OBJ_BOX_SOURCE = """
            package kettle.ref

            object ObjBox:
              var x: Int = 0
            """
    }

    @Test
    fun `a class-body var is a MUTABLE-flagged VALDEF`() {
        val root = compile("Box.scala", BOX_SOURCE.trimIndent(), "kettle/ref/Box.tasty")
        val template = root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val valDef = template.childrenWith(TastyFormat.VALDEF()).single { it.name == "x" }
        assertTrue(valDef.hasFlag(TastyFormat.MUTABLE()), "MUTABLE flag missing on VALDEF x: $valDef")
    }

    @Test
    fun `a class-body var gets a separate x_= setter DEFDEF flagged MUTABLE and FIELDaccessor`() {
        val root = compile("Box.scala", BOX_SOURCE.trimIndent(), "kettle/ref/Box.tasty")
        val template = root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val setter = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "x_=" }
        assertTrue(setter.hasFlag(TastyFormat.MUTABLE()), "setter's own MUTABLE flag missing")
        assertTrue(setter.hasFlag(TastyFormat.FIELDaccessor()), "setter's own FIELDaccessor flag missing")
        val param = setter.child(TastyFormat.PARAM())!!
        assertEquals(1, setter.childrenWith(TastyFormat.PARAM()).size, "expected exactly one setter parameter")
        assertTrue(param.name != null, "setter parameter should carry a name")
    }

    @Test
    fun `an object-body var gets the identical VALDEF plus sibling x_= setter DEFDEF pairing a class-body var already gets`() {
        val root = compile("ObjBox.scala", OBJ_BOX_SOURCE.trimIndent(), "kettle/ref/ObjBox.tasty")
        val template = root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val valDef = template.childrenWith(TastyFormat.VALDEF()).single { it.name == "x" }
        assertTrue(valDef.hasFlag(TastyFormat.MUTABLE()), "MUTABLE flag missing on object-body VALDEF x: $valDef")
        val setter = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "x_=" }
        assertTrue(setter.hasFlag(TastyFormat.MUTABLE()), "object-body setter's own MUTABLE flag missing")
        assertTrue(setter.hasFlag(TastyFormat.FIELDaccessor()), "object-body setter's own FIELDaccessor flag missing")
        val param = setter.child(TastyFormat.PARAM())!!
        assertEquals(1, setter.childrenWith(TastyFormat.PARAM()).size, "expected exactly one setter parameter")
        assertTrue(param.name != null, "setter parameter should carry a name")
    }
}
