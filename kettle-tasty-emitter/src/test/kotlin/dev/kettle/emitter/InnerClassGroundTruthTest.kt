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
 * **This shape is a COMPARISON REFERENCE, NOT A TARGET.** Option B (`13-CONTEXT.md`) deliberately does NOT
 * produce a genuine Scala 3 inner class. It produces a companion-hosted class with the outer instance as a
 * leading ordinary constructor parameter. This dump exists so the gap between what Kettle emits and what
 * native Scala would emit is a written, measured fact rather than an unexamined assumption, and so a future
 * v2 attempt at Option A (path-dependent `outer.Inner` via `SELECTtpt`) has a starting point.
 *
 * Records, against the pinned real `scala3-compiler_3` in this repo, the exact TASTY shape scalac itself
 * pickles for a native `class Outer { class Inner }` inner class — TEMPLATE placement, the zero-outer-argument
 * constructor (the outer is carried by the PREFIX, not by an argument — the direct opposite of
 * `InnerClassIrProbeTest`'s measured Kotlin descriptor `(Lkettle/sample/Outer;I)V`, which is the Option A /
 * Option B fork), and its contrast against the frozen companion-hosted non-`inner` nested-class triple
 * (`ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS`) — plus, by real JVM execution, that the native
 * construction path through the outer prefix executes correctly.
 *
 * If a future Scala 3 bump changes these bytes, THIS test — not the pickler — is what must be re-measured.
 *
 * The `Compiled` / `compile(fileName, source, tastyRelPath)` / `flatTags(node)` helpers, and the
 * `AstNode.child`/`childrenWith` extensions, are copied from `TypeAliasGroundTruthTest`/
 * `ArrowShapeGroundTruthTest`; only the temp-dir prefix is renamed. Run on BOTH matrix legs, sequentially
 * (`-PscalaTestVersion=3.8.4` then `-PscalaTestVersion=3.3.8`) — the documented concurrent-Gradle-build
 * corruption hazard (08-05 / 08-10). Never concurrently.
 */
class InnerClassGroundTruthTest {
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
        val out = Files.createTempDirectory("kettle-innerclass-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val tastyFile = out.resolve(tastyRelPath)
        check(Files.exists(tastyFile)) {
            "expected tasty at $tastyRelPath but scalac wrote:\n" +
                Files
                    .walk(out)
                    .use { p ->
                        p
                            .filter { Files.isRegularFile(it) }
                            .map { out.relativize(it).toString() }
                            .sorted()
                            .toList()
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
            n.children.forEach { visit(it) }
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

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    companion object {
        //language=Scala
        val OUTER_SOURCE = """
            package kettle.ref

            class Outer(val label: String):
              class Inner(val n: Int):
                def describe: String = label + ":" + n
        """.trimIndent()

        //language=Scala
        val OUTER_PROBE_SOURCE = """
            package kettle.ref

            class Outer(val label: String):
              class Inner(val n: Int):
                def describe: String = label + ":" + n

            object OuterProbe:
              def run: String =
                val o = new Outer("L")
                val i = new o.Inner(5)
                i.describe
        """.trimIndent()
    }

    @Test
    fun `a native Scala inner class TYPEDEF sits inside its outer's TEMPLATE`() {
        val c = compile("Outer.scala", OUTER_SOURCE, "kettle/ref/Outer.tasty")

        val outerTypeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Outer", outerTypeDef.name)
        val outerTemplate = outerTypeDef.child(TastyFormat.TEMPLATE())!!

        val innerTypeDef = outerTemplate.childrenWith(TastyFormat.TYPEDEF()).firstOrNull { it.name == "Inner" }
        assertTrue(
            innerTypeDef != null,
            "expected a direct-child TYPEDEF named Inner inside Outer's own TEMPLATE:\n" + render(c.root),
        )
        assertTrue(
            innerTypeDef!!.child(TastyFormat.TEMPLATE()) != null,
            "the native inner class Inner must itself be a full class TYPEDEF with its own TEMPLATE:\n" +
                render(innerTypeDef),
        )

        // Negative: Inner must NOT be a member of any companion object/module class of Outer, and must NOT
        // be a direct child of the root PACKAGE.
        val directPackageChild = c.root.children.any { it.tag == TastyFormat.TYPEDEF() && it.name == "Inner" }
        assertFalse(directPackageChild, "Inner must not be a direct PACKAGE child:\n" + render(c.root))

        val companionModules = c.root.children.filter {
            it.tag == TastyFormat.TYPEDEF() &&
                it.name?.endsWith("$") == true
        }
        val innerInsideCompanion = companionModules.any { module ->
            module.child(TastyFormat.TEMPLATE())?.childrenWith(TastyFormat.TYPEDEF())?.any { it.name == "Inner" } ==
                true
        }
        assertFalse(
            innerInsideCompanion,
            "Inner must not be a member of any companion/module class TEMPLATE:\n" + render(c.root),
        )
    }

    @Test
    fun `a native Scala inner class constructor takes NO outer parameter`() {
        val c = compile("Outer.scala", OUTER_SOURCE, "kettle/ref/Outer.tasty")

        val outerTypeDef = c.root.child(TastyFormat.TYPEDEF())!!
        val outerTemplate = outerTypeDef.child(TastyFormat.TEMPLATE())!!
        val innerTypeDef = outerTemplate.childrenWith(TastyFormat.TYPEDEF()).first { it.name == "Inner" }
        val innerTemplate = innerTypeDef.child(TastyFormat.TEMPLATE())!!

        val innerCtor = innerTemplate.childrenWith(TastyFormat.DEFDEF()).first { it.name == "<init>" }
        val params = innerCtor.childrenWith(TastyFormat.PARAM())
        assertEquals(
            listOf("n"),
            params.map { it.name },
            "Inner's <init> PARAM list drifted -- expected exactly the declared `n` parameter, no synthesized " +
                "outer argument (the outer is carried by the PREFIX, not by a constructor argument):\n" +
                render(innerCtor),
        )
        // The direct contrast with InnerClassIrProbeTest.OUTER_INNER_CTOR_DESCRIPTOR = "(Lkettle/sample/Outer;I)V":
        // Kotlin makes the outer an ARGUMENT; Scala makes it a PREFIX. That single contrast IS the Option
        // A/Option B fork.
    }

    @Test
    fun `the native shape does not use the frozen companion-hosted nested triple`() {
        val c = compile("Outer.scala", OUTER_SOURCE, "kettle/ref/Outer.tasty")
        val outerTypeDef = c.root.child(TastyFormat.TYPEDEF())!!
        val outerTemplate = outerTypeDef.child(TastyFormat.TEMPLATE())!!

        val tags = flatTags(outerTemplate)
        val frozenTriple = listOf(TastyFormat.TYPEDEF(), TastyFormat.VALDEF(), TastyFormat.TYPEDEF())
        val containsFrozenTriple = tags.windowed(3).any { it == frozenTriple }
        assertFalse(
            containsFrozenTriple,
            "the native `inner class` shape must NOT reuse the frozen companion-hosted nested triple " +
                "(TYPEDEF, VALDEF, TYPEDEF -- ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS) -- " +
                "Kettle's existing (non-inner) nested-class model and Scala's native inner-class model are " +
                "different constructs:\n" + render(outerTemplate),
        )

        // Also directly: Inner has no companion VALDEF/module-TYPEDEF sibling pair inside Outer's TEMPLATE.
        val innerCompanionValDef = outerTemplate.childrenWith(TastyFormat.VALDEF()).any { it.name == "Inner" }
        assertFalse(
            innerCompanionValDef,
            "Inner must not carry an own companion VALDEF inside Outer's TEMPLATE (that shape is reserved " +
                "for Kettle's static, non-inner, companion-hosted nested-class routing):\n" + render(outerTemplate),
        )
    }

    @Test
    fun `a native Scala inner class is constructed through its outer prefix and executes`() {
        val out = Files.createTempDirectory("kettle-innerclass-exec")
        val result = ScalaOracle.compile(mapOf("Outer.scala" to OUTER_PROBE_SOURCE), out)
        assertTrue(result.success, "reference compile failed:\n" + result.output)

        val invoked = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.OuterProbe", "run")
        assertEquals(
            "L:5",
            invoked,
            "expected the native inner class, constructed through its outer prefix (`new o.Inner(5)`), to " +
                "read both outer (`label`) and inner (`n`) state; got: $invoked -- this is the VALUE the " +
                "Option-B acceptance test in 13-03 must reproduce through the Kettle path, same observable " +
                "behaviour, different call syntax",
        )
    }
}
