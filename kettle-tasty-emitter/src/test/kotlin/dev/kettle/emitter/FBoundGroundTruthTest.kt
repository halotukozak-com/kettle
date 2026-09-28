package dev.kettle.emitter

import dev.kettle.emitter.support.AstAddress
import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real scalac's native TASTY for class-level F-bounded type parameters, both matrix legs: the
 * argument-position shape (`Sorter[T <: Comparable[T]]`) and the CRTP head-position shape
 * (`Builder[T <: Builder[T]]`). Every self-reference is an address-based TYPEREFsymbol; Kettle's
 * pickler must match these shapes.
 */
class FBoundGroundTruthTest {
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
        val out = Files.createTempDirectory("kettle-fbound-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    /** Preorder flattened tag list of the whole subtree rooted at [node]. */
    private fun flatTags(node: AstNode): List<Int> {
        val into = mutableListOf<Int>()

        fun visit(n: AstNode) {
            into += n.tag
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    private fun descendants(root: AstNode): List<AstNode> = listOf(root) + root.children.flatMap { descendants(it) }

    private fun render(node: AstNode, depth: Int = 0): String = buildString {
        append("  ".repeat(depth))
        append(node.tagName).append('(').append(node.tag).append(')')
        node.name?.let { append(" name=\"").append(it).append('"') }
        append('\n')
        node.children.forEach { append(render(it, depth + 1)) }
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun classLevelTypeParamT(c: Compiled, className: String): AstNode {
        val cls = descendants(c.root).first { it.tag == TastyFormat.TYPEDEF() && it.name == className }
        val template = cls.child(TastyFormat.TEMPLATE()) ?: error("no TEMPLATE on $className:\n" + render(cls))
        return template.childrenWith(TastyFormat.TYPEPARAM()).firstOrNull { it.name == "T" }
            ?: error("no class-level TYPEPARAM 'T' on $className:\n" + render(template))
    }

    /** The class type parameter `T`, re-declared inside the primary constructor's own DEFDEF. */
    private fun ctorTypeParamT(c: Compiled, className: String): AstNode {
        val cls = descendants(c.root).first { it.tag == TastyFormat.TYPEDEF() && it.name == className }
        val template = cls.child(TastyFormat.TEMPLATE()) ?: error("no TEMPLATE on $className:\n" + render(cls))
        val ctor = template.childrenWith(TastyFormat.DEFDEF()).firstOrNull { it.name == "<init>" }
            ?: error("no primary constructor DEFDEF on $className:\n" + render(template))
        return descendants(ctor).firstOrNull { it.tag == TastyFormat.TYPEPARAM() && it.name == "T" }
            ?: error("no ctor-copy TYPEPARAM 'T' on $className's <init>:\n" + render(ctor))
    }

    /** Definition-node targets of every descendant of [node] carrying one of [tags], in preorder. */
    private fun refTargets(c: Compiled, node: AstNode, tags: Set<Int>): List<String> =
        descendants(node).filter { it.tag in tags }.map { AstAddress.definitionAt(c.asts, c.names, it.nameRef!!) }

    /** Definition-node targets of every TYPEREFsymbol descendant of [node], in preorder. */
    private fun symbolRefTargets(c: Compiled, node: AstNode): List<String> =
        refTargets(c, node, setOf(TastyFormat.TYPEREFsymbol()))

    // ---- Real scalac's native class-level f-bound: argument position (Sorter[T <: Comparable[T]]) -----

    @Test
    fun `real scalac's native class Sorter of T bounded by Comparable of T pickles a class-level TYPEPARAM whose inner T is recorded`() {
        val c = compile("Sorter.scala", NATIVE_SORTER_SOURCE, "kettle/ref/Sorter.tasty")
        val typeParamT = classLevelTypeParamT(c, "Sorter")
        val tags = flatTags(typeParamT)
        val targets = symbolRefTargets(c, typeParamT)

        println(
            "[FBoundGroundTruthTest] Sorter class-level TYPEPARAM ${ScalaOracle.scalaVersion}\n" +
                render(typeParamT) + "targets: $targets\n",
        )

        assertEquals(
            NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS,
            tags,
            "native class-level TYPEPARAM 'T' preorder tag sequence drifted. If a Scala 3 bump moved this, " +
                "re-freeze NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS from this render:\n" + render(typeParamT),
        )

        val innerTIsTyperefDirect = flatTags(typeParamT).contains(TastyFormat.TYPEREFdirect())
        assertEquals(
            NATIVE_CLASS_FBOUND_INNER_T_IS_TYPEREFDIRECT,
            innerTIsTyperefDirect,
            "MEASURED: the `T` appearing inside the `Comparable[T]` class-level bound is encoded as " +
                (if (innerTIsTyperefDirect) "a TYPEREFdirect (63) self-reference" else "an owner-qualified by-name projection (no TYPEREFdirect)") +
                ".\n" + render(typeParamT),
        )

        assertEquals(
            NATIVE_SORTER_SYMBOL_REF_TARGETS,
            targets,
            "every TYPEREFsymbol inside Sorter's class-level TYPEPARAM must resolve to the same definition " +
                "nodes measured before. Re-freeze NATIVE_SORTER_SYMBOL_REF_TARGETS from: $targets",
        )
    }

    @Test
    fun `real scalac accepts and executes the native class-level f-bound -- both legs`() {
        val out = Files.createTempDirectory("kettle-fbound-exec")
        val result = ScalaOracle.compile(mapOf("SorterProbe.scala" to EXEC_PROBE_SOURCE), out)
        assertTrue(result.success, "real scalac rejected a native class-level f-bound + consumer:\n" + result.output)
        val value = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.SorterProbe", "run")
        assertEquals(
            5,
            value,
            "MEASURED: `new Sorter[Num](Num(9)).pick(Num(4))` == 9 - 4 == 5. This is the value the Kettle " +
                "path must reproduce for this shape; got: $value",
        )
    }

    // ---- Real scalac's native class-level f-bound: CRTP head position (Builder[T <: Builder[T]]) ------

    @Test
    fun `real scalac's native CRTP class Builder of T bounded by Builder of T pickles a class-level TYPEPARAM with address-based self-references`() {
        val c = compile("Builder.scala", NATIVE_BUILDER_SOURCE, "kettle/ref/Builder.tasty")
        val typeParamT = classLevelTypeParamT(c, "Builder")
        val tags = flatTags(typeParamT)
        val targets = symbolRefTargets(c, typeParamT)

        println(
            "[FBoundGroundTruthTest] Builder (CRTP) class-level TYPEPARAM ${ScalaOracle.scalaVersion}\n" +
                render(typeParamT) + "targets: $targets\n",
        )

        assertEquals(
            NATIVE_CRTP_CLASS_FBOUND_TYPEPARAM_TAGS,
            tags,
            "native CRTP class-level TYPEPARAM 'T' preorder tag sequence drifted. If a Scala 3 bump moved " +
                "this, re-freeze NATIVE_CRTP_CLASS_FBOUND_TYPEPARAM_TAGS from this render:\n" + render(typeParamT),
        )
        assertEquals(
            NATIVE_CRTP_SYMBOL_REF_TARGETS,
            targets,
            "every TYPEREFsymbol inside Builder's class-level TYPEPARAM must resolve to the same definition " +
                "nodes measured before. Re-freeze NATIVE_CRTP_SYMBOL_REF_TARGETS from: $targets",
        )
    }

    @Test
    fun `real scalac accepts and executes the native CRTP f-bound -- both legs`() {
        val out = Files.createTempDirectory("kettle-crtp-exec")
        val result = ScalaOracle.compile(mapOf("BuilderProbe.scala" to BUILDER_EXEC_PROBE_SOURCE), out)
        assertTrue(result.success, "real scalac rejected a native CRTP class-level f-bound + consumer:\n" + result.output)
        val value = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.BuilderProbe", "run")
        assertEquals(
            5,
            value,
            "MEASURED: `new Builder[Counter](2).total(new Counter(3))` == 2 + 3 == 5. This is the value the " +
                "Kettle path must reproduce for this shape; got: $value",
        )
    }

    // ---- Real scalac's native primary-constructor ctor-copy of the class type parameter -----------------

    @Test
    fun `real scalac's native primary constructor re-declares the class type parameter with its own bound shape`() {
        val sorter = compile("Sorter.scala", NATIVE_SORTER_SOURCE, "kettle/ref/Sorter.tasty")
        val sorterCtorT = ctorTypeParamT(sorter, "Sorter")
        val sorterCtorTags = flatTags(sorterCtorT)
        val sorterCtorTargets = refTargets(sorter, sorterCtorT, setOf(TastyFormat.TYPEREFdirect(), TastyFormat.TYPEREFsymbol()))

        val builder = compile("Builder.scala", NATIVE_BUILDER_SOURCE, "kettle/ref/Builder.tasty")
        val builderCtorT = ctorTypeParamT(builder, "Builder")
        val builderCtorTags = flatTags(builderCtorT)
        val builderCtorTargets = refTargets(builder, builderCtorT, setOf(TastyFormat.TYPEREFdirect(), TastyFormat.TYPEREFsymbol()))

        println(
            "[FBoundGroundTruthTest] Sorter ctor-copy TYPEPARAM ${ScalaOracle.scalaVersion}\n" +
                render(sorterCtorT) + "targets: $sorterCtorTargets\n" +
                "[FBoundGroundTruthTest] Builder ctor-copy TYPEPARAM ${ScalaOracle.scalaVersion}\n" +
                render(builderCtorT) + "targets: $builderCtorTargets\n",
        )

        assertEquals(
            NATIVE_SORTER_CTOR_TYPEPARAM_TAGS,
            sorterCtorTags,
            "native ctor-copy TYPEPARAM 'T' preorder tag sequence drifted for Sorter. Re-freeze " +
                "NATIVE_SORTER_CTOR_TYPEPARAM_TAGS from this render:\n" + render(sorterCtorT),
        )
        assertEquals(
            NATIVE_SORTER_CTOR_REF_TARGETS,
            sorterCtorTargets,
            "Re-freeze NATIVE_SORTER_CTOR_REF_TARGETS from: $sorterCtorTargets",
        )
        assertEquals(
            NATIVE_CRTP_CTOR_TYPEPARAM_TAGS,
            builderCtorTags,
            "native ctor-copy TYPEPARAM 'T' preorder tag sequence drifted for Builder. Re-freeze " +
                "NATIVE_CRTP_CTOR_TYPEPARAM_TAGS from this render:\n" + render(builderCtorT),
        )
        assertEquals(
            NATIVE_CRTP_CTOR_REF_TARGETS,
            builderCtorTargets,
            "Re-freeze NATIVE_CRTP_CTOR_REF_TARGETS from: $builderCtorTargets",
        )
    }

    internal companion object {
        //language=Scala
        const val NATIVE_SORTER_SOURCE = "package kettle.ref\n\n" +
            "class Sorter[T <: Comparable[T]](val value: T):\n" +
            "  def pick(other: T): Int = value.compareTo(other)\n"

        //language=Scala
        const val EXEC_PROBE_SOURCE = "package kettle.ref\n\n" +
            "class Sorter[T <: Comparable[T]](val value: T):\n" +
            "  def pick(other: T): Int = value.compareTo(other)\n\n" +
            "final class Num(val n: Int) extends Comparable[Num]:\n" +
            "  def compareTo(o: Num): Int = n - o.n\n\n" +
            "object SorterProbe:\n" +
            "  def run: Int = new Sorter[Num](new Num(9)).pick(new Num(4))\n"

        //language=Scala
        const val NATIVE_BUILDER_SOURCE = "package kettle.ref\n\n" +
            "class Builder[T <: Builder[T]](val count: Int):\n" +
            "  def total(other: T): Int = count + other.count\n"

        //language=Scala
        const val BUILDER_EXEC_PROBE_SOURCE = "package kettle.ref\n\n" +
            "class Builder[T <: Builder[T]](val count: Int):\n" +
            "  def total(other: T): Int = count + other.count\n\n" +
            "final class Counter(n: Int) extends Builder[Counter](n)\n\n" +
            "object BuilderProbe:\n" +
            "  def run: Int = new Builder[Counter](2).total(new Counter(3))\n"

        /**
         * Real scalac's native class-level `TYPEPARAM T` preorder tag sequence for
         * `class Sorter[T <: Comparable[T]]`. Frozen from the measurement; byte-structurally identical on
         * both matrix legs (only interned-name-table indices differ, which flatTags does not observe).
         */
        val NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 163, 117, 64, 161, 117, 64, 116, 90, 116, 64, 6, 22)
        // MEASURED (both legs, 2026-09-28):
        //   TYPEPARAM(133) T
        //     TYPEBOUNDS(163)
        //       TYPEREF(117) Nothing -> TERMREFpkg(64) scala                       (lo)
        //       APPLIEDtype(161)                                                    (hi = Comparable[T])
        //         TYPEREF(117) Comparable -> TERMREFpkg(64) java.lang
        //         TYPEREFsymbol(116) -> THIS(90) -> TYPEREFsymbol(116) -> TERMREFpkg(64) kettle.ref   (the inner T)
        //     PRIVATE(6) LOCAL(22)

        /**
         * Whether the inner `T` inside the `Comparable[T]` class-level bound is a `TYPEREFdirect` (63)
         * self-reference (`true`) or an owner-qualified by-name projection (`false`).
         *
         * MEASURED `false`: the self-reference is `TYPEREFsymbol` (116), an ADDRESS-based reference into
         * `Sorter`'s own not-yet-fully-defined symbol, not `TYPEREFdirect`. The by-name form Kettle's
         * pickler writes today for this position needs `Sorter`'s own symbol fully resolved while still
         * completing `Sorter`'s own bound, which cycles.
         */
        const val NATIVE_CLASS_FBOUND_INNER_T_IS_TYPEREFDIRECT: Boolean = false

        /**
         * Definition-node targets of every `TYPEREFsymbol` inside Sorter's class-level `TYPEPARAM T`, in
         * preorder: the address each one resolves to, read back with [AstAddress.definitionAt]. The outer
         * `T` self-reference targets its own `TYPEPARAM`; its `THIS`-prefix targets the owning `Sorter`.
         */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_SORTER_SYMBOL_REF_TARGETS: List<String> = listOf("TYPEPARAM T", "TYPEDEF Sorter")

        /**
         * Real scalac's native class-level `TYPEPARAM T` preorder tag sequence for
         * `class Builder[T <: Builder[T]]` -- CRTP: the bound's HEAD (`Builder`, not just its argument
         * `T`) is itself a `TYPEREFsymbol`, address-based, prefixed only by `TERMREFpkg` (no `THIS`
         * needed -- a top-level class can reference its own not-yet-complete symbol directly).
         */
        // MEASURED (both legs, 2026-09-28):
        //   TYPEPARAM(133) T
        //     TYPEBOUNDS(163)
        //       TYPEREF(117) Nothing -> TERMREFpkg(64) scala                                (lo)
        //       APPLIEDtype(161)                                                             (hi = Builder[T])
        //         TYPEREFsymbol(116) -> TERMREFpkg(64) kettle.ref                             (head = Builder itself)
        //         TYPEREFsymbol(116) -> THIS(90) -> <shared cached owner ref>                 (arg = T)
        //     PRIVATE(6) LOCAL(22)
        val NATIVE_CRTP_CLASS_FBOUND_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 163, 117, 64, 161, 116, 64, 116, 90, 61, 6, 22)

        /**
         * Definition-node targets of every `TYPEREFsymbol` inside Builder's class-level `TYPEPARAM T`, in
         * preorder: the HEAD self-reference targets `Builder`'s own `TYPEDEF`; the argument targets `T`'s
         * own `TYPEPARAM`.
         */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_CRTP_SYMBOL_REF_TARGETS: List<String> = listOf("TYPEDEF Builder", "TYPEPARAM T")

        /**
         * Real scalac's native ctor-copy `TYPEPARAM T` preorder tag sequence, Sorter's primary
         * constructor -- a different production (`TYPEBOUNDStpt`/`IDENTtpt`) than the class-level copy,
         * with a `TYPEREFdirect` (not `TYPEREFsymbol`) self-reference for the inner `T`.
         */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_SORTER_CTOR_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 164, 61, 162, 111, 61, 111, 63)

        /** Definition-node target of the `TYPEREFdirect` inside Sorter's ctor-copy `TYPEPARAM T`. */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_SORTER_CTOR_REF_TARGETS: List<String> = listOf("TYPEPARAM T")

        /**
         * Real scalac's native ctor-copy `TYPEPARAM T` preorder tag sequence, Builder's primary
         * constructor -- byte-structurally identical to Sorter's ctor copy (same `TYPEBOUNDStpt` shape,
         * same `TYPEREFdirect` self-reference for `T`); the CRTP head position is by-named here, not
         * address-based, unlike the class-level copy.
         */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_CRTP_CTOR_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 164, 61, 162, 111, 61, 111, 63)

        /** Definition-node target of the `TYPEREFdirect` inside Builder's ctor-copy `TYPEPARAM T`. */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_CRTP_CTOR_REF_TARGETS: List<String> = listOf("TYPEPARAM T")
    }
}
