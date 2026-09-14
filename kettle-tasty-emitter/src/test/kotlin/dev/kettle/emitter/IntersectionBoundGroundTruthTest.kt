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
 * **MEASUREMENT ONLY — this file carries NO requirement ID.**
 *
 * BOUNDS-01 is ticked only by 15-03. This file changes NO production code. It records the exact TASTY shape
 * real `scala3-compiler_3` (both matrix legs, `3.8.4` then `3.3.8`, run sequentially — the documented
 * concurrent-Gradle-build corruption hazard) itself pickles for a type parameter with an INTERSECTION upper
 * bound (`T <: A & B`), so 15-02's intersection-bound writer reproduces a MEASURED shape, not an assumed one.
 *
 * It was written to resolve `15-RESEARCH.md` § "Open Questions" 1 and 2 — and it OVERTURNS their central
 * assumption. **ASSERT WHAT YOU MEASURE:**
 *
 *  - `15-RESEARCH.md` / `15-CONTEXT.md` assumed real scalac pickles `A & B` as an `ANDtype` (165) node
 *    directly in the hi-position of BOTH `TYPEBOUNDStpt` (164, method/ctor) and `TYPEBOUNDS` (163, class).
 *    **That is only true for the CLASS-level `TYPEBOUNDS` slot.** For the method- and constructor-level
 *    `TYPEBOUNDStpt` slot, real scalac writes the *syntactic* infix form: an `APPLIEDtpt` (162) whose tycon
 *    is `scala.&` and whose arguments are the two bounds — `&[A, B]`, NOT `ANDtype(A, B)`.
 *  - CLASS-level (`TYPEBOUNDS` 163) `ANDtype` operands are **bare `TYPEREF`** (semantic types).
 *  - METHOD/CTOR-level (`TYPEBOUNDStpt` 164) `APPLIEDtpt(scala.&)` operands are **`IDENTtpt`-wrapped**
 *    (the same identifier sugar every other written type tree carries).
 *  - Nesting for 3+ bounds is LEFT-associative in both encodings (`&[&[A,B],C]` / `ANDtype(ANDtype(A,B),C)`),
 *    with no inter-operand `SHAREDtype` back-reference standing in for a bound.
 *
 * The two consequential machine-readable outputs for 15-02 live in `15-ANDTYPE-VERDICT.md`.
 *
 * If a future Scala 3 bump moves these bytes, THIS file is what gets re-measured — not `Scala3TreePickler`.
 *
 * The `Compiled` / `compile(fileName, source, tastyRelPath)` / `flatTags` / `descendants` / `render` /
 * `AstNode.child` / `AstNode.childrenWith` helpers are copied verbatim from `InnerClassGroundTruthTest`;
 * only the temp-dir prefix is renamed to `kettle-intersectionbound-shape`.
 */
class IntersectionBoundGroundTruthTest {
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
        val out = Files.createTempDirectory("kettle-intersectionbound-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val tastyFile = out.resolve(tastyRelPath)
        check(Files.exists(tastyFile)) {
            "expected tasty at $tastyRelPath but scalac wrote:\n" +
                Files.walk(out)
                    .use { p ->
                        p.filter { Files.isRegularFile(it) }.map { out.relativize(it).toString() }.sorted().toList()
                    }.joinToString("\n")
        }
        val layout = TastyDump.parse(Files.readAllBytes(tastyFile))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    /** Preorder flattened tag list of the whole subtree rooted at [node] — the cheapest shape assertion. */
    private fun flatTags(node: AstNode): List<Int> {
        val into = mutableListOf<Int>()

        fun visit(n: AstNode) {
            into += n.tag
            for (node in n.children) {
                visit(node)
            }
        }
        visit(node)
        return into
    }

    /** Every node in [root]'s subtree, preorder. */
    private fun descendants(root: AstNode): List<AstNode> = listOf(root) + root.children.flatMap { descendants(it) }

    private fun findNamed(
        root: AstNode,
        tag: Int,
        name: String,
    ): AstNode = descendants(root).firstOrNull { it.tag == tag && it.name == name }
        ?: error("no node tag=$tag name=$name in:\n" + render(root))

    private fun render(node: AstNode, depth: Int = 0): String = buildString {
        append("  ".repeat(depth))
        append(node.tagName).append('(').append(node.tag).append(')')
        node.name?.let { append(" name=\"").append(it).append('"') }
        append('\n')
        node.children.forEach { append(render(it, depth + 1)) }
    }

    private fun tagNames(tags: List<Int>): List<String> =
        tags.map { runCatching { TastyFormat.astTagToString(it) }.getOrElse { "tag$it" } }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    /** The hi-position node of a `TYPEBOUNDStpt` / `TYPEBOUNDS`: its 2nd child that is a real type tree. */
    private fun hiOf(bounds: AstNode): AstNode {
        val typeChildren = bounds.children.filter { it.tag >= TastyFormat.firstNatTreeTag() }
        return typeChildren.getOrNull(1)
            ?: error("no hi node in bounds:\n" + render(bounds))
    }

    private fun methodTypeParam(
        c: Compiled,
        moduleClass: String,
        method: String,
    ): AstNode {
        val mc = findNamed(c.root, TastyFormat.TYPEDEF(), moduleClass)
        val defDef = findNamed(mc, TastyFormat.DEFDEF(), method)
        return defDef.child(TastyFormat.TYPEPARAM())
            ?: error("no TYPEPARAM on $moduleClass.$method:\n" + render(defDef))
    }

    private fun classLevelTypeParam(c: Compiled, className: String): AstNode {
        val cls = findNamed(c.root, TastyFormat.TYPEDEF(), className)
        val template = cls.child(TastyFormat.TEMPLATE())!!
        return template.childrenWith(TastyFormat.TYPEPARAM()).first { it.name == "T" }
    }

    /** children-first name join — turns a ref chain (`TERMREFpkg java.lang` <- `TYPEREF Comparable`) into a dotted name. */
    private fun dottedName(ref: AstNode): String {
        val parts = mutableListOf<String>()

        fun walk(n: AstNode) {
            n.children.forEach { walk(it) }
            n.name?.let { parts += it }
        }
        walk(ref)
        return parts.joinToString(".")
    }

    companion object {
        //language=Scala
        private val METHOD_TWO_BOUND_SOURCE =
            """
            package kettle.ref

            trait A { def a: Int }
            trait B { def b: Int }

            object Bounds:
              def pick[T <: A & B](x: T): Int = x.a + x.b
            """.trimIndent()

        //language=Scala
        private val METHOD_THREE_BOUND_SOURCE =
            """
            package kettle.ref

            trait A { def a: Int }
            trait B { def b: Int }
            trait C { def c: Int }

            object Bounds3:
              def pick[T <: A & B & C](x: T): Int = x.a + x.b + x.c
            """.trimIndent()

        //language=Scala
        private val CLASS_TWO_BOUND_SOURCE =
            """
            package kettle.ref

            trait A { def a: Int }
            trait B { def b: Int }

            class Holder[T <: A & B](val value: T):
              def sum: Int = value.a + value.b
            """.trimIndent()

        //language=Scala
        private val CLASS_THREE_BOUND_SOURCE =
            """
            package kettle.ref

            trait A { def a: Int }
            trait B { def b: Int }
            trait C { def c: Int }

            class Holder3[T <: A & B & C](val value: T):
              def sum: Int = value.a + value.b + value.c
            """.trimIndent()

        //language=Scala
        private val FBOUND_COMPONENT_SOURCE =
            """
            package kettle.ref

            object FBound:
              def maxOf[T <: Comparable[T] & java.io.Serializable](x: T, y: T): T =
                if x.compareTo(y) >= 0 then x else y
            """.trimIndent()

        //language=Scala
        private val DEP_SOURCE =
            """
            package kettle.ref

            trait A { def a: Int }
            trait B { def b: Int }

            final class AB(val a: Int, val b: Int) extends A, B, java.io.Serializable

            object Bounds:
              def pick[T <: A & B](x: T): Int = x.a + x.b

            class Holder[T <: A & B](val value: T):
              def sum: Int = value.a + value.b

            object BoundsProbe:
              def run: Int =
                val ab = AB(3, 4)
                Bounds.pick(ab) + Holder(ab).sum
            """.trimIndent()

        //language=Scala
        private val CONSUMER_OK_SOURCE =
            """
            package kettle.consumer

            object Use:
              def f(x: kettle.ref.AB): Int = kettle.ref.Bounds.pick(x) + new kettle.ref.Holder(x).sum
            """.trimIndent()

        //language=Scala
        private val CONSUMER_BAD_SOURCE =
            """
            package kettle.consumer

            class OnlyA extends kettle.ref.A:
              def a: Int = 1

            object BadUse:
              def f(x: OnlyA): Int = kettle.ref.Bounds.pick(x)
            """.trimIndent()

        /**
         * `Bounds.pick[T <: A & B]`'s `TYPEPARAM` subtree, preorder-flattened. Measured against real scalac
         * on BOTH legs. **The hi half of the `TYPEBOUNDStpt` (164) is NOT an `ANDtype` (165)** — it is an
         * `APPLIEDtpt` (162) of the tycon `scala.&` applied to `IDENTtpt`-wrapped operands `A` and `B`
         * (`&[A, B]`, the syntactic infix form). This overturns `15-RESEARCH.md` Open Question 1's hypothesis
         * for the method/ctor slot.
         */
        val NATIVE_METHOD_INTERSECTION_TYPEPARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(), // 133
                TastyFormat.TYPEBOUNDStpt(), // 164
                TastyFormat.TYPEREF(), // 117  Nothing (lo)
                TastyFormat.SHAREDtype(), // 61   Nothing's `scala` qualifier, interned earlier
                TastyFormat.APPLIEDtpt(), // 162  &[A, B] — NOT ANDtype
                TastyFormat.IDENTtpt(), // 111  the `&` tycon (written identifier)
                TastyFormat.TYPEREF(), // 117
                TastyFormat.TERMREFpkg(), // 64   scala
                TastyFormat.IDENTtpt(), // 111  operand A
                TastyFormat.TYPEREF(), // 117
                TastyFormat.SHAREDtype(), // 61   kettle.ref, interned earlier
                TastyFormat.IDENTtpt(), // 111  operand B
                TastyFormat.TYPEREF(), // 117
                TastyFormat.SHAREDtype(), // 61
            )

        /**
         * `Holder[T <: A & B]`'s CLASS-level `TYPEPARAM` subtree (the `TEMPLATE`'s own TYPEPARAM child, tag
         * `TYPEBOUNDS` 163), preorder-flattened. **Here the hi half IS a direct `ANDtype` (165)** with BARE
         * `TYPEREF` operands (no `IDENTtpt` wrapper — semantic types, not written trees). Trailing `PRIVATE`
         * `LOCAL` flags are the class-level type-param marker set a method-level TYPEPARAM does not carry.
         */
        val NATIVE_CLASS_INTERSECTION_TYPEPARAM_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEPARAM(), // 133
                TastyFormat.TYPEBOUNDS(), // 163  (not TYPEBOUNDStpt 164)
                TastyFormat.TYPEREF(), // 117  Nothing (lo)
                TastyFormat.TERMREFpkg(), // 64   scala
                TastyFormat.ANDtype(), // 165  A & B — direct, unwrapped
                TastyFormat.TYPEREF(), // 117  operand A (bare)
                TastyFormat.TERMREFpkg(), // 64   kettle.ref
                TastyFormat.TYPEREF(), // 117  operand B (bare)
                TastyFormat.SHAREDtype(), // 61   kettle.ref, interned
                TastyFormat.PRIVATE(), // 6
                TastyFormat.LOCAL(), // 22
            )

        /**
         * `Bounds3.pick[T <: A & B & C]`'s hi-position subtree (starting AT the hi node), preorder-flattened.
         * Method slot → `APPLIEDtpt`. LEFT-associative: `&[ &[A, B], C ]` — the outer `&`'s 2nd argument is
         * the inner `APPLIEDtpt`, its 3rd argument is the bare operand `C`.
         */
        val NATIVE_THREE_BOUND_HI_TAGS: List<Int> =
            listOf(
                TastyFormat.APPLIEDtpt(), // 162  &[ &[A,B], C ]
                TastyFormat.IDENTtpt(), // 111  outer `&` tycon
                TastyFormat.TYPEREF(), // 117
                TastyFormat.TERMREFpkg(), // 64   scala
                TastyFormat.APPLIEDtpt(), // 162  inner &[A, B]
                TastyFormat.IDENTtpt(), // 111  inner `&` tycon
                TastyFormat.SHAREDtype(), // 61   shared with the outer `&`
                TastyFormat.IDENTtpt(), // 111  A
                TastyFormat.TYPEREF(), // 117
                TastyFormat.SHAREDtype(), // 61
                TastyFormat.IDENTtpt(), // 111  B
                TastyFormat.TYPEREF(), // 117
                TastyFormat.SHAREDtype(), // 61
                TastyFormat.IDENTtpt(), // 111  C
                TastyFormat.TYPEREF(), // 117
                TastyFormat.SHAREDtype(), // 61
            )

        /**
         * `Holder3[T <: A & B & C]`'s CLASS-level hi-position subtree (starting at the hi `ANDtype`),
         * preorder-flattened. LEFT-associative: `ANDtype(ANDtype(A, B), C)` — the outer `ANDtype`'s LEFT
         * child is the inner `ANDtype`, its RIGHT child is the bare operand `C`.
         */
        val NATIVE_CLASS_THREE_BOUND_HI_TAGS: List<Int> =
            listOf(
                TastyFormat.ANDtype(), // 165  ANDtype( ANDtype(A,B), C )
                TastyFormat.ANDtype(), // 165  inner ANDtype(A, B)
                TastyFormat.TYPEREF(), // 117  A
                TastyFormat.TERMREFpkg(), // 64   kettle.ref
                TastyFormat.TYPEREF(), // 117  B
                TastyFormat.SHAREDtype(), // 61
                TastyFormat.TYPEREF(), // 117  C
                TastyFormat.SHAREDtype(), // 61
            )

        /**
         * `true` iff real scalac wraps EVERY operand of a CLASS-level `ANDtype` (163→165) intersection bound
         * in an `IDENTtpt` sugar node. **Measured `false`** — `ANDtype` operands are bare `TYPEREF`
         * (semantic types). 15-02's class-level `andType` writer therefore emits bare
         * `typeRef(bound, owner)` operands, exactly mirroring the single-bound path.
         */
        const val NATIVE_ANDTYPE_OPERANDS_IDENTTPT_WRAPPED: Boolean = false

        /**
         * `true` iff real scalac wraps every operand of the METHOD/CTOR-level `APPLIEDtpt(scala.&)` form in
         * an `IDENTtpt` sugar node. **Measured `true`** — the tpt slot holds written type trees. 15-02's
         * method/ctor `andType` writer emits `IDENTtpt(name, typeRef(bound))` operands.
         */
        const val NATIVE_TPT_INTERSECTION_OPERANDS_IDENTTPT_WRAPPED: Boolean = true

        /** Native dotted name real scalac resolves for an unqualified `Comparable` bound component. */
        const val NATIVE_COMPARABLE_DOTTED_NAME: String = "java.lang.Comparable"

        /** Native dotted name for the `java.io.Serializable` bound component. */
        const val NATIVE_SERIALIZABLE_DOTTED_NAME: String = "java.io.Serializable"
    }

    @Test
    fun `a native two-bound METHOD type parameter uses APPLIEDtpt over scala-and in the TYPEBOUNDStpt hi-position`() {
        val c = compile("Bounds.scala", METHOD_TWO_BOUND_SOURCE, "kettle/ref/Bounds.tasty")
        val tp = methodTypeParam(c, "Bounds$", "pick")
        val bounds = tp.child(TastyFormat.TYPEBOUNDStpt())
            ?: error("no TYPEBOUNDStpt on T:\n" + render(tp))
        val hi = hiOf(bounds)

        // MEASURED: the method-level slot does NOT use ANDtype (165) — it uses APPLIEDtpt (162) of `scala.&`.
        assertEquals(
            TastyFormat.APPLIEDtpt(),
            hi.tag,
            "method-level intersection bound hi must be APPLIEDtpt(scala.&) — real scalac does NOT write " +
                "ANDtype (165) in the TYPEBOUNDStpt (164) slot, overturning 15-RESEARCH Open Question 1:\n" +
                render(tp),
        )
        assertEquals(
            "&",
            hi.children.first().name,
            "the APPLIEDtpt tycon must be `&` (scala.&):\n" + render(hi),
        )
        assertEquals(
            NATIVE_METHOD_INTERSECTION_TYPEPARAM_TAGS,
            flatTags(tp),
            "real-scalac method-level intersection TYPEPARAM shape drifted.\nmeasured tags: " +
                tagNames(flatTags(tp)) + "\n" + render(tp),
        )
    }

    @Test
    fun `each ANDtype operand's wrapping is recorded`() {
        // CLASS-level: ANDtype operands are BARE TYPEREF.
        val holder = compile("Holder.scala", CLASS_TWO_BOUND_SOURCE, "kettle/ref/Holder.tasty")
        val andNode = hiOf(classLevelTypeParam(holder, "Holder").child(TastyFormat.TYPEBOUNDS())!!)
        assertEquals(TastyFormat.ANDtype(), andNode.tag, "class-level hi must be ANDtype:\n" + render(andNode))
        val classOperandsBare = andNode.children.all { it.tag == TastyFormat.TYPEREF() }
        val classOperandsWrapped = andNode.children.all { it.tag == TastyFormat.IDENTtpt() }
        assertTrue(
            classOperandsBare || classOperandsWrapped,
            "ANDtype operands must be uniformly bare TYPEREF or uniformly IDENTtpt-wrapped; got " +
                andNode.children.map { it.tagName } + ":\n" + render(andNode),
        )
        assertEquals(
            NATIVE_ANDTYPE_OPERANDS_IDENTTPT_WRAPPED,
            classOperandsWrapped,
            "recorded NATIVE_ANDTYPE_OPERANDS_IDENTTPT_WRAPPED drifted — got operands " +
                andNode.children.map { it.tagName } + ":\n" + render(andNode),
        )

        // METHOD-level: APPLIEDtpt(scala.&) operands (arguments after the tycon) ARE IDENTtpt-wrapped.
        val bounds = compile("Bounds.scala", METHOD_TWO_BOUND_SOURCE, "kettle/ref/Bounds.tasty")
        val applied = hiOf(methodTypeParam(bounds, "Bounds$", "pick").child(TastyFormat.TYPEBOUNDStpt())!!)
        val tptOperands = applied.children.drop(1) // drop the `&` tycon
        assertEquals(
            NATIVE_TPT_INTERSECTION_OPERANDS_IDENTTPT_WRAPPED,
            tptOperands.all { it.tag == TastyFormat.IDENTtpt() },
            "recorded NATIVE_TPT_INTERSECTION_OPERANDS_IDENTTPT_WRAPPED drifted — got operands " +
                tptOperands.map { it.tagName } + ":\n" + render(applied),
        )
    }

    @Test
    fun `a native two-bound CLASS type parameter puts ANDtype in the TYPEBOUNDS hi-position`() {
        val c = compile("Holder.scala", CLASS_TWO_BOUND_SOURCE, "kettle/ref/Holder.tasty")
        val classTp = classLevelTypeParam(c, "Holder")
        val bounds = classTp.child(TastyFormat.TYPEBOUNDS())
            ?: error("class-level T must carry TYPEBOUNDS (163), not TYPEBOUNDStpt (164):\n" + render(classTp))
        val hi = hiOf(bounds)

        assertEquals(
            TastyFormat.ANDtype(),
            hi.tag,
            "class-level intersection bound hi must be a direct ANDtype (165) under TYPEBOUNDS (163):\n" +
                render(classTp),
        )
        assertEquals(
            NATIVE_CLASS_INTERSECTION_TYPEPARAM_TAGS,
            flatTags(classTp),
            "real-scalac class-level intersection TYPEPARAM shape drifted (tag is TYPEBOUNDS 163, not " +
                "TYPEBOUNDStpt 164).\nmeasured tags: " + tagNames(flatTags(classTp)) + "\n" + render(classTp),
        )
    }

    @Test
    fun `a native THREE-bound type parameter left-nests as intersection of A B and C`() {
        // METHOD slot: &[ &[A,B], C ].
        val m = compile("Bounds3.scala", METHOD_THREE_BOUND_SOURCE, "kettle/ref/Bounds3.tasty")
        val mHi = hiOf(methodTypeParam(m, "Bounds3$", "pick").child(TastyFormat.TYPEBOUNDStpt())!!)
        assertEquals(TastyFormat.APPLIEDtpt(), mHi.tag, "method 3-bound hi must be APPLIEDtpt:\n" + render(mHi))
        assertEquals(
            TastyFormat.APPLIEDtpt(),
            mHi.children[1].tag,
            "LEFT argument (index 1, after tycon) of the outer & must itself be an APPLIEDtpt — " +
                "left-associative &[&[A,B],C]:\n" + render(mHi),
        )
        assertFalse(
            mHi.children[2].tag == TastyFormat.APPLIEDtpt(),
            "RIGHT argument (index 2) must be the plain operand C, NOT a nested & (would be " +
                "right-associative):\n" + render(mHi),
        )
        assertEquals(
            NATIVE_THREE_BOUND_HI_TAGS,
            flatTags(mHi),
            "real-scalac method 3-bound hi shape drifted.\nmeasured tags: " + tagNames(flatTags(mHi)) + "\n" +
                render(mHi),
        )

        // CLASS slot: ANDtype( ANDtype(A,B), C ).
        val cl = compile("Holder3.scala", CLASS_THREE_BOUND_SOURCE, "kettle/ref/Holder3.tasty")
        val cHi = hiOf(classLevelTypeParam(cl, "Holder3").child(TastyFormat.TYPEBOUNDS())!!)
        assertEquals(TastyFormat.ANDtype(), cHi.tag, "class 3-bound hi must be ANDtype:\n" + render(cHi))
        assertEquals(
            TastyFormat.ANDtype(),
            cHi.children[0].tag,
            "LEFT child of the outer ANDtype must itself be an ANDtype — left-associative " +
                "ANDtype(ANDtype(A,B),C):\n" + render(cHi),
        )
        assertFalse(
            cHi.children[1].tag == TastyFormat.ANDtype(),
            "RIGHT child must be the plain operand C, NOT a nested ANDtype:\n" + render(cHi),
        )
        assertEquals(
            NATIVE_CLASS_THREE_BOUND_HI_TAGS,
            flatTags(cHi),
            "real-scalac class 3-bound hi shape drifted.\nmeasured tags: " + tagNames(flatTags(cHi)) + "\n" +
                render(cHi),
        )
    }

    @Test
    fun `no inter-operand SHAREDtype back-reference appears between the intersection operands`() {
        // CLASS ANDtype (2 and 3 bounds): every operand written in full, none a SHAREDtype stand-in.
        val holder = compile("Holder.scala", CLASS_TWO_BOUND_SOURCE, "kettle/ref/Holder.tasty")
        val and2 = hiOf(classLevelTypeParam(holder, "Holder").child(TastyFormat.TYPEBOUNDS())!!)
        val holder3 = compile("Holder3.scala", CLASS_THREE_BOUND_SOURCE, "kettle/ref/Holder3.tasty")
        val and3 = hiOf(classLevelTypeParam(holder3, "Holder3").child(TastyFormat.TYPEBOUNDS())!!)

        fun assertNoOperandSharedType(n: AstNode) {
            if (n.tag == TastyFormat.ANDtype()) {
                n.children.forEach { operand ->
                    assertFalse(
                        operand.tag == TastyFormat.SHAREDtype(),
                        "an ANDtype operand is a SHAREDtype back-reference:\n" + render(n),
                    )
                    assertNoOperandSharedType(operand)
                }
            }
        }
        assertNoOperandSharedType(and2)
        assertNoOperandSharedType(and3)

        // METHOD APPLIEDtpt: the bound arguments (after the `&` tycon) are never SHAREDtype stand-ins.
        val bounds = compile("Bounds.scala", METHOD_TWO_BOUND_SOURCE, "kettle/ref/Bounds.tasty")
        val applied = hiOf(methodTypeParam(bounds, "Bounds$", "pick").child(TastyFormat.TYPEBOUNDStpt())!!)
        applied.children.drop(1).forEach {
            assertFalse(
                it.tag == TastyFormat.SHAREDtype(),
                "an APPLIEDtpt bound argument is a SHAREDtype back-reference:\n" + render(applied),
            )
        }
    }

    @Test
    fun `the f-bound-component intersection Comparable of T and java io Serializable is a valid native shape`() {
        val c = compile("FBound.scala", FBOUND_COMPONENT_SOURCE, "kettle/ref/FBound.tasty")
        val tp = methodTypeParam(c, "FBound$", "maxOf")
        val hi = hiOf(tp.child(TastyFormat.TYPEBOUNDStpt())!!)

        assertEquals(
            TastyFormat.APPLIEDtpt(),
            hi.tag,
            "the f-bound-component intersection hi is the method-slot APPLIEDtpt(scala.&) form:\n" + render(tp),
        )
        assertEquals("&", hi.children.first().name, "tycon must be `&`:\n" + render(hi))

        // operand 1: Comparable[T] — an APPLIEDtpt whose argument references the param T as IDENTtpt->TYPEREFdirect.
        val comparableApplied = hi.children[1]
        assertEquals(
            TastyFormat.APPLIEDtpt(),
            comparableApplied.tag,
            "the `Comparable[T]` operand must be an APPLIEDtpt:\n" + render(hi),
        )
        val tArg = comparableApplied.children.drop(1).single()
        assertEquals(
            TastyFormat.IDENTtpt(),
            tArg.tag,
            "`T` inside Comparable[T] must be IDENTtpt-wrapped:\n" + render(comparableApplied),
        )
        assertEquals("T", tArg.name)
        assertEquals(
            TastyFormat.TYPEREFdirect(),
            tArg.children.single().tag,
            "`T` inside Comparable[T] resolves via TYPEREFdirect (63) to the enclosing method's own param:\n" +
                render(comparableApplied),
        )

        // operand 2: java.io.Serializable — written qualified, so it is a SELECTtpt chain, not a TYPEREF.
        val serializable = hi.children[2]
        assertEquals(
            TastyFormat.SELECTtpt(),
            serializable.tag,
            "`java.io.Serializable` (written qualified) is a SELECTtpt chain:\n" + render(hi),
        )
        assertEquals("Serializable", serializable.name)

        val comparableRef = descendants(hi).first { it.tag == TastyFormat.TYPEREF() && it.name == "Comparable" }
        assertEquals(
            NATIVE_COMPARABLE_DOTTED_NAME,
            dottedName(comparableRef),
            "native dotted name for `Comparable` drifted:\n" + render(hi),
        )
        assertEquals(
            NATIVE_SERIALIZABLE_DOTTED_NAME,
            dottedName(serializable),
            "native dotted name for `Serializable` drifted:\n" + render(hi),
        )
    }

    @Test
    fun `scalac ACCEPTS the dumped intersection bound — a consumer module resolves it`() {
        val dep = Files.createTempDirectory("kettle-intersectionbound-dep")
        val depResult = ScalaOracle.compile(mapOf("Dep.scala" to DEP_SOURCE), dep, options = listOf("-Werror"))
        assertTrue(depResult.success, "dep compile failed:\n" + depResult.output)

        val okOut = Files.createTempDirectory("kettle-intersectionbound-consumer-ok")
        val ok =
            ScalaOracle.compile(
                mapOf("Use.scala" to CONSUMER_OK_SOURCE),
                okOut,
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            ok.success,
            "a consumer module could not resolve `Bounds.pick` / `Holder` from the dumped TASTY — scalac " +
                "failed to unpickle its own intersection bound:\n" + ok.output,
        )

        val badOut = Files.createTempDirectory("kettle-intersectionbound-consumer-bad")
        val bad =
            ScalaOracle.compile(
                mapOf("BadUse.scala" to CONSUMER_BAD_SOURCE),
                badOut,
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertFalse(
            bad.success,
            "a type satisfying only bound `A` (not `B`) must be REJECTED at scalac compile time — the " +
                "negative control that makes the acceptance meaningful:\n" + bad.output,
        )
    }

    @Test
    fun `the native intersection-bounded declarations execute`() {
        val dep = Files.createTempDirectory("kettle-intersectionbound-exec")
        val depResult = ScalaOracle.compile(mapOf("Dep.scala" to DEP_SOURCE), dep, options = listOf("-Werror"))
        assertTrue(depResult.success, "dep compile failed:\n" + depResult.output)

        val invoked = ScalaOracle.invokeObjectMethod(listOf(dep), "kettle.ref.BoundsProbe", "run")
        assertEquals(
            14,
            invoked,
            "expected `Bounds.pick(AB(3,4))` (== 7) + `Holder(AB(3,4)).sum` (== 7) == 14 — this is the " +
                "VALUE the 15-02 MultipleUpperBoundsAcceptanceTest must reproduce through the Kettle path " +
                "with the same observable behaviour; got: $invoked",
        )
    }
}
