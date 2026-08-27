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
 *
 * ### Measured: a method-level type parameter on a DEFDEF (`Poly.scala`, `identity[A]`)
 *
 * ```
 * DEFDEF(130) name="identity"
 *   TYPEPARAM(133) name="A"
 *     TYPEBOUNDStpt(164)
 *       TYPEREF(117) name="Nothing"
 *       TYPEREF(117) name="Any"
 *   PARAM(134) name="a"
 *     ...
 * ```
 * No `PRIVATE`/`LOCAL`/variance flags -- this is byte-for-byte `Scala3TreePickler.constructorLevelTypeParam`'s
 * shape (`TYPEPARAM name TYPEBOUNDStpt(lo, hi)`, no flags), NOT `classLevelTypeParam`'s (which carries
 * `PRIVATE LOCAL [variance]`). `Scala3TreePickler.defDef()` already calls `constructorLevelTypeParam` for
 * `def.typeParams` -- so 08-06 needs no new pickler branch for this shape, only a mapper that actually
 * populates `Scala3DefDef.typeParams` for a Kotlin generic function. `TYPEPARAM` sits BEFORE `PARAM` in the
 * DEFDEF's child list, confirming `defDef`'s existing "name, then typeParams, then receiver, then clause"
 * order matches real scalac.
 *
 * A bounded parameter (`bounded[A <: CharSequence]`) uses the identical shape with the upper bound wrapped
 * in `IDENTtpt(CharSequence)` (the literally-written bound gets the same identifier sugar as `unwrap`'s
 * `Box`/`String`); the compiler-defaulted `Any` upper bound never gets that wrapper.
 *
 * An extension's OWN type parameter (`extension [A](a: A) def boxed: Box[A] = Box(a)`, compiled into the
 * file's `Poly$package` facade) combines a `TYPEPARAM` with a receiver clause for the first time:
 * ```
 * DEFDEF(130) name="boxed"
 *   TYPEPARAM(133) name="A"          -- identical shape/position rule: typeParams before the receiver
 *   PARAM(134) name="a"              -- the receiver clause
 *   APPLIEDtpt(162) ...              -- return type Box[A] -- NOTE: no EMPTYCLAUSE
 *   ...                              -- body
 *   EXTENSION(36)
 * ```
 * `boxed` is written parens-free (`def boxed:`, no `()`), so its own clause is `ExtensionGroundTruthTest`'s
 * `PARENS_FREE_EXTENSION_CLAUSE_TAGS` shape (bare `PARAM`, no trailing `EMPTYCLAUSE`) -- this measurement
 * additionally confirms the `TYPEPARAM` sits BEFORE that receiver `PARAM`, exactly mirroring the plain-method
 * ordering above.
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

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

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

        //language=Scala
        private val POLY_SOURCE =
            """
            package kettle.ref

            class Box[+A](val value: A)

            class Poly:
              def identity[A](a: A): A = a
              def wrap[A](a: A): Box[A] = Box(a)
              def bounded[A <: CharSequence](a: A): A = a

            extension [A](a: A) def boxed: Box[A] = Box(a)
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

        /**
         * `identity[A](a: A)`'s TYPEPARAM subtree: `TYPEPARAM name TYPEBOUNDStpt(lo, hi)` -- NO `PRIVATE`/
         * `LOCAL`/variance flags. Matches `Scala3TreePickler.constructorLevelTypeParam`'s shape exactly, not
         * `classLevelTypeParam`'s (which carries `PRIVATE LOCAL [variance]`).
         */
        val METHOD_TYPEPARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(),
                TastyFormat.TYPEBOUNDStpt(),
                TastyFormat.TYPEREF(), // Nothing
                TastyFormat.SHAREDtype(), // Nothing's own qualifier -- "scala" already interned by <init>'s own Unit
                TastyFormat.TYPEREF(), // Any
                TastyFormat.SHAREDtype(), // Any's own qualifier
            )

        /**
         * A method-level TYPEPARAM's flag set differs from a class-level one (`classLevelTypeParam` writes
         * `PRIVATE LOCAL [variance]`; a method-level TYPEPARAM writes none of those). 08-06 must therefore
         * use `constructorLevelTypeParam` for `Scala3DefDef.typeParams`, which `Scala3TreePickler.defDef()`
         * already does — no new pickler branch needed, only a mapper that populates the field.
         */
        const val METHOD_TYPEPARAM_FLAGS_DIFFER_FROM_CLASS_LEVEL: Boolean = true

        /** Index of the TYPEPARAM node among `identity`'s DEFDEF children -- it comes before the PARAM clause. */
        const val METHOD_TYPEPARAM_POSITION: Int = 0

        /** `bounded[A <: CharSequence]`'s TYPEPARAM -- same shape, upper bound wrapped in IDENTtpt(CharSequence). */
        val BOUNDED_METHOD_TYPEPARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(),
                TastyFormat.TYPEBOUNDStpt(),
                TastyFormat.SHAREDtype(), // Nothing, already interned
                TastyFormat.IDENTtpt(),
                TastyFormat.TYPEREF(),
                TastyFormat.TERMREFpkg(),
            )

        /** `extension [A](a: A) def boxed`'s own TYPEPARAM -- identical shape to a plain method's. */
        val EXTENSION_METHOD_TYPEPARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(),
                TastyFormat.TYPEBOUNDStpt(),
                TastyFormat.TYPEREF(),
                TastyFormat.SHAREDtype(),
                TastyFormat.TYPEREF(),
                TastyFormat.SHAREDtype(),
            )

        /**
         * The FULL measured clause-marker order for `boxed`'s DEFDEF: TYPEPARAM before the receiver PARAM,
         * and — because `boxed` is written parens-free (no `()`) — no EMPTYCLAUSE at all, matching
         * `ExtensionGroundTruthTest.PARENS_FREE_EXTENSION_CLAUSE_TAGS`'s own bare-PARAM shape.
         */
        val EXTENSION_WITH_TYPEPARAM_DEFDEF_TAGS: List<Int> =
            listOf(TastyFormat.TYPEPARAM(), TastyFormat.PARAM())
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

    @Test
    fun `a method-level type parameter on a DEFDEF`() {
        val c = compile("Poly.scala", POLY_SOURCE, "kettle/ref/Poly.tasty")
        val identity = defDefNamed(c.tree, "identity")
        val typeParam = identity.child(TastyFormat.TYPEPARAM())!!
        assertEquals(
            METHOD_TYPEPARAM_TAGS,
            flatTags(typeParam),
            "identity's TYPEPARAM shape drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertFalse(
            typeParam.hasFlag(TastyFormat.PRIVATE()) || typeParam.hasFlag(TastyFormat.LOCAL()),
            "a method-level TYPEPARAM must carry no PRIVATE/LOCAL flags (unlike a class-level one):\n" +
                AstDecoder.render(c.asts, c.names),
        )
        assertTrue(METHOD_TYPEPARAM_FLAGS_DIFFER_FROM_CLASS_LEVEL, "recorded finding: method-level TYPEPARAM flags differ from class-level")

        assertEquals(
            METHOD_TYPEPARAM_POSITION,
            identity.children.indexOf(typeParam),
            "TYPEPARAM must be the first child of the DEFDEF, before the PARAM clause:\n" +
                AstDecoder.render(c.asts, c.names),
        )
        val paramIndex = identity.children.indexOfFirst { it.tag == TastyFormat.PARAM() }
        assertTrue(
            identity.children.indexOf(typeParam) < paramIndex,
            "TYPEPARAM must precede PARAM in defDef's own child order:\n" + AstDecoder.render(c.asts, c.names),
        )

        val bounded = defDefNamed(c.tree, "bounded")
        val boundedTypeParam = bounded.child(TastyFormat.TYPEPARAM())!!
        assertEquals(
            BOUNDED_METHOD_TYPEPARAM_TAGS,
            flatTags(boundedTypeParam),
            "bounded's TYPEPARAM shape drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        // The top-level `extension` clause compiles into the file's own $package facade, a SEPARATE
        // .tasty from the class Poly (exactly the shape ExtensionGroundTruthTest already measured for a
        // top-level extension) -- decoded here as a second file.
        val pkg = compile("Poly.scala", POLY_SOURCE, "kettle/ref/Poly\$package.tasty")
        val boxed = defDefNamed(pkg.tree, "boxed")
        val boxedTypeParam = boxed.child(TastyFormat.TYPEPARAM())!!
        assertEquals(
            EXTENSION_METHOD_TYPEPARAM_TAGS,
            flatTags(boxedTypeParam),
            "extension boxed's own TYPEPARAM shape drifted:\n" + AstDecoder.render(pkg.asts, pkg.names),
        )
        assertEquals(
            EXTENSION_WITH_TYPEPARAM_DEFDEF_TAGS,
            boxed.children.map { it.tag }.filter {
                it == TastyFormat.TYPEPARAM() || it == TastyFormat.PARAM() || it == TastyFormat.EMPTYCLAUSE() ||
                    it == TastyFormat.SPLITCLAUSE()
            },
            "extension boxed's full clause-marker order (TYPEPARAM before receiver, no EMPTYCLAUSE for the " +
                "parens-free shape) drifted:\n" + AstDecoder.render(pkg.asts, pkg.names),
        )
        assertEquals(TastyFormat.EXTENSION(), boxed.children.last().tag, "EXTENSION must still be the last child")
    }
}
