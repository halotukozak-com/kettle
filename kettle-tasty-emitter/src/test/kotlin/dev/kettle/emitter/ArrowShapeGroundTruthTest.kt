package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Scala 3 TASTY shapes real Arrow source forces Kettle to emit for the first time. Measured directly
 * from the pinned `scala3-compiler_3` in this repo -- never from recollection or from `08-RESEARCH.md`.
 * Consumed by 08-06 (applied generics, method-level type parameters) and 08-07 (nested classes). If one of
 * these fails after a Scala 3 bump, the pickler -- not this test -- is what has to change.
 *
 * ### Measured: an applied generic type in a signature position (`Applied.scala`, `unwrap`'s PARAM `b`)
 *
 * ```
 * PARAM(134) name="b"
 *   APPLIEDtpt(162) len=14
 *     IDENTtpt(111) name="Box"
 *       TYPEREF(117) name="Box"
 *         TERMREFpkg(64) name="kettle.ref"
 *     IDENTtpt(111) name="String"
 *       TYPEREF(117) name="String"
 *         TERMREF(115) name="Predef"
 *           SHAREDtype(61)              -- back-reference to java.lang.String, interned earlier
 * ```
 * The head tag is `162` (`APPLIEDtpt`) -- IDENTICAL to `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`'s own
 * head tag, confirming the DISCRIMINATOR this task exists to settle: a general signature-position applied
 * type uses the exact same node kind as the enum companion's `values: Array[Color]` result type. The one
 * real difference is that real scalac wraps each tycon/argument component in an `IDENTtpt(name)` sugar
 * node (preserving the identifier the programmer literally wrote) around the semantic `TYPEREF`, whereas
 * Kettle's existing `Scala3TreePickler.appliedType()`/`typeRef()` writer emits a bare `TYPEREF` with no
 * `IDENTtpt` wrapper. This is not a new shape 08-06 must add: it is the SAME kind of deliberate,
 * real-scalac-accepted simplification already established for constructor parameters (04-04's own class
 * KDoc: "constructor parameter types stay TYPEREF, not IDENTtpt"). No fixture in this file exercises
 * whether dotc rejects the unwrapped form; 08-06 inherits that same accepted-simplification precedent
 * rather than re-deriving it.
 *
 * A nested applied argument (`nested`'s `b: Box[Box[Int]]`) proves recursion: the inner `Box[Int]` argument
 * is a second, un-wrapped `APPLIEDtpt` (an applied compound expression never gets the `IDENTtpt` sugar
 * wrapper reserved for bare identifiers).
 */
class ArrowShapeGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()
    }

    /** Compiles [source] and decodes the ASTs of the `.tasty` at [tastyRelPath]. */
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
    ): Compiled {
        val out = Files.createTempDirectory("kettle-arrow-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    /** Preorder flattened tag list of the whole subtree rooted at [node] -- the cheapest shape assertion. */
    private fun flatTags(node: AstNode): List<Int> {
        val into = mutableListOf<Int>()
        fun visit(n: AstNode) {
            into += n.tag
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    /** Depth-first search for the single DEFDEF named [defName] anywhere in [roots]. */
    private fun defDefNamed(
        roots: List<AstNode>,
        defName: String,
    ): AstNode {
        val found = mutableListOf<AstNode>()
        fun visit(n: AstNode) {
            if (n.tag == TastyFormat.DEFDEF() && n.name == defName) found += n
            n.children.forEach(::visit)
        }
        roots.forEach(::visit)
        return found.singleOrNull() ?: error("expected exactly one DEFDEF named '$defName', found ${found.size}")
    }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    companion object {
        //language=Scala
        private val APPLIED_SOURCE =
            """
            package kettle.ref

            class Box[+A](val value: A)

            class Applied:
              def unwrap(b: Box[String]): String = b.value
              def rewrap(b: Box[Int]): Box[Int] = b
              def nested(b: Box[Box[Int]]): Box[Int] = b.value
            """.trimIndent()

        /** The literal measured head tag for a declared applied generic type. Assert against 04-01's own constant too. */
        const val APPLIED_TPT_TAG: Int = 162 // TastyFormat.APPLIEDtpt() -- Scala3TreePickler.APPLIED_TYPE_TAG hardcodes 162

        /**
         * `unwrap(b: Box[String])`'s PARAM `b` type-tree subtree, preorder-flattened: `APPLIEDtpt` over an
         * `IDENTtpt`-wrapped tycon (`Box`) and an `IDENTtpt`-wrapped argument (`String`, resolved through
         * `Predef` to a `SHAREDtype` back-reference to `java.lang.String`). See this class's own KDoc for
         * the full annotated dump.
         */
        val APPLIED_SIGNATURE_PARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.APPLIEDtpt(),
                TastyFormat.IDENTtpt(),
                TastyFormat.TYPEREF(),
                TastyFormat.TERMREFpkg(),
                TastyFormat.IDENTtpt(),
                TastyFormat.TYPEREF(),
                TastyFormat.TERMREF(),
                TastyFormat.SHAREDtype(),
            )

        /** `rewrap(b: Box[Int]): Box[Int]`'s return-type tree, preorder-flattened -- same head tag, argument via `Int`. */
        val APPLIED_SIGNATURE_RETURN_TAGS: List<Int> =
            listOf(
                TastyFormat.APPLIEDtpt(),
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(), // Box, already interned by unwrap's own PARAM
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(), // Int, already interned inside unwrap's body
            )

        /**
         * `nested(b: Box[Box[Int]])`'s PARAM type-tree: proves recursion -- the inner `Box[Int]` argument is
         * itself a bare (non-`IDENTtpt`-wrapped) `APPLIEDtpt`, never a further compound-expression wrapper.
         */
        val APPLIED_NESTED_ARGUMENT_TAGS: List<Int> =
            listOf(
                TastyFormat.APPLIEDtpt(),
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(),
                TastyFormat.APPLIEDtpt(), // the nested Box[Int] argument -- no IDENTtpt wrapper
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(),
                TastyFormat.IDENTtpt(),
                TastyFormat.SHAREDtype(),
            )
    }

    @Test
    fun `an applied generic type in a signature position`() {
        val c = compile("Applied.scala", APPLIED_SOURCE, "kettle/ref/Applied.tasty")
        val unwrap = defDefNamed(c.tree, "unwrap")
        val paramB = unwrap.childrenWith(TastyFormat.PARAM()).single { it.name == "b" }
        val paramType = paramB.children.single()
        assertEquals(
            APPLIED_TPT_TAG,
            paramType.tag,
            "applied type in signature position drifted from measured tag:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertEquals(162, APPLIED_TPT_TAG, "Scala3TreePickler.APPLIED_TYPE_TAG hardcodes 162; if scalac moved it, the pickler must move too")
        assertEquals(
            APPLIED_SIGNATURE_PARAM_TAGS,
            flatTags(paramType),
            "unwrap's PARAM b type-tree shape drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        val rewrap = defDefNamed(c.tree, "rewrap")
        val returnType = rewrap.children.first { it.tag != TastyFormat.PARAM() }
        assertEquals(
            APPLIED_SIGNATURE_RETURN_TAGS,
            flatTags(returnType),
            "rewrap's return-type shape drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        val nested = defDefNamed(c.tree, "nested")
        val nestedParamType = nested.childrenWith(TastyFormat.PARAM()).single { it.name == "b" }.children.single()
        assertEquals(
            APPLIED_NESTED_ARGUMENT_TAGS,
            flatTags(nestedParamType),
            "nested's PARAM b type-tree shape (recursion) drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        // The discriminator: identical head tag to the enum companion's already-measured applied result type.
        assertEquals(
            EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG,
            paramType.tag,
            "a signature-position applied type must use the SAME node kind as the enum companion's " +
                "values: Array[Color] result type -- if this fails, appliedType() needs a genuinely new shape:\n" +
                AstDecoder.render(c.asts, c.names),
        )
    }
}
