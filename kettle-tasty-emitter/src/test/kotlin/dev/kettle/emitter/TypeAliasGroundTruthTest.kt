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
 * Records, against the pinned real `scala3-compiler_3` in this repo, the exact TASTY shape scalac itself
 * pickles for a package-level Scala 3 `type` alias — monomorphic (`type Name = Box`) and function-typed
 * (`type F = Int => String`) — plus, by real JVM EXECUTION, whether such a bare top-level alias is
 * definitionally transparent to `Mirror` derivation and to pattern matching. This is the target shape
 * Phase 12's `typealias` emission (12-02) is built against; `Scala3TreePickler.typeAlias()` (which emits
 * `TYPEDEF <name> <bare type>`, no `TEMPLATE`) either matches this measurement or must be changed to.
 *
 * If a future Scala 3 bump changes these bytes, THIS test — not the pickler — is what must be re-measured.
 *
 * The `Compiled` / `compile(fileName, source, tastyRelPath)` / `flatTags(node)` helpers are copied from
 * `ArrowShapeGroundTruthTest`; only the temp-dir prefix is renamed. Run on BOTH matrix legs independently
 * (`-PscalaTestVersion=3.8.4` then `-PscalaTestVersion=3.3.8`, sequentially — the documented
 * concurrent-Gradle-build corruption hazard, 08-05 / 08-10).
 *
 * ### Measured: package-level `type` alias membership (`Alias.scala`)
 *
 * Both top-level `type` members of `Alias.scala` land in `kettle/ref/Alias$package.tasty`. MEASURED
 * (both legs): each alias `TYPEDEF` sits directly inside the `Alias$package$` module-CLASS `TEMPLATE`
 * (alongside the synthetic `<init>` / `writeReplace` DEFDEFs), NOT as a direct child of the root
 * `PACKAGE`. So [PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE] is `true`: 12-02's existing
 * `Scala3ObjectDef.typeAliases` `$package`-object route is confirmed correct and needs no new pickler
 * branch. (Had it been `false`, 12-02 would have needed a third top-level entry.)
 *
 * ### Measured: function-type alias RHS (`type F = Int => String`)
 *
 * Real scalac writes the RHS as an applied `scala.Function1` type. A Kettle-emitted alias would instead
 * write `kotlin.jvm.functions.Function1` (FIDELITY-07). The two are DELIBERATELY different — only the
 * STRUCTURE (an `APPLIEDtpt` over a `FunctionN` tycon) is being reused, not the exact name.
 *
 * ### Measured: transparency
 *
 * A bare top-level `type` alias IS definitionally transparent. With `-Werror`, real scalac compiles
 * `summon[scala.deriving.Mirror.ProductOf[B]]` (where `type B = Box`) and `case Box(v)` matched against a
 * `val b: B`, and the compiled `AliasProbe.run` EXECUTES on a real JVM to the asserted `"7|9"` — the typer
 * sees straight through the alias to the real `Box` symbol, no extra machinery needed. Confirmed on both
 * matrix legs. 12-03 re-proves this end-to-end through a Kettle-emitted alias.
 */
class TypeAliasGroundTruthTest {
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
        val out = Files.createTempDirectory("kettle-typealias-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val tastyFile = out.resolve(tastyRelPath)
        check(Files.exists(tastyFile)) {
            "expected tasty at $tastyRelPath but scalac wrote:\n" +
                Files.walk(out).use { p -> p.filter { Files.isRegularFile(it) }.map { out.relativize(it).toString() }.sorted().toList() }
                    .joinToString("\n")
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
    ): AstNode =
        descendants(root).firstOrNull { it.tag == tag && it.name == name }
            ?: error("no node tag=$tag name=$name in:\n" + render(root))

    private fun render(
        node: AstNode,
        depth: Int = 0,
    ): String =
        buildString {
            append("  ".repeat(depth))
            append(node.tagName).append('(').append(node.tag).append(')')
            node.name?.let { append(" name=\"").append(it).append('"') }
            append('\n')
            node.children.forEach { append(render(it, depth + 1)) }
        }

    companion object {
        //language=Scala
        private val ALIAS_SOURCE =
            """
            package kettle.ref

            case class Box(x: Int)

            type Name = Box
            type F = Int => String
            """.trimIndent()

        /** The `$package` module-CLASS TYPEDEF name for `Alias.scala` (note the trailing `$`). */
        private const val PACKAGE_MODULE_NAME: String = "Alias\$package\$"

        /**
         * `type Name = Box`'s `TYPEDEF` subtree, preorder-flattened. Measured against real scalac —
         * a bare `TYPEDEF` with a type RHS and NO `TEMPLATE` (see [MONOMORPHIC_ALIAS_HAS_NO_TEMPLATE]).
         */
        val MONOMORPHIC_ALIAS_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEDEF(),
                TastyFormat.IDENTtpt(), // Box (the literally-written identifier sugar)
                TastyFormat.TYPEREF(), // Box's semantic type ref
                TastyFormat.SHAREDtype(), // Box's qualifier, interned earlier in the unit
            )

        /** Measured: `type Name = Box` pickles with no `TEMPLATE` node anywhere in its subtree. */
        const val MONOMORPHIC_ALIAS_HAS_NO_TEMPLATE: Boolean = true

        /**
         * 12-02's single load-bearing input. `true`: the package-level alias `TYPEDEF` is a member of the
         * `Alias$package` module-class `TEMPLATE` — 12-02's `$package`-object route
         * (`Scala3ObjectDef.typeAliases`) is confirmed correct and needs no new pickler branch. `false`:
         * the alias is a direct child of the root `PACKAGE` — 12-02 needs a third top-level entry and the
         * SUMMARY must say so loudly. Fixture: `Alias.scala` (`type Name = Box` at package level).
         */
        const val PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE: Boolean = true

        /**
         * `type F = Int => String`'s `TYPEDEF` subtree, preorder-flattened. Real scalac writes the RHS as
         * an applied `scala.Function1`; Kettle will write `kotlin.jvm.functions.Function1` — only the
         * STRUCTURE is reused, see this class's KDoc.
         */
        val FUNCTION_TYPE_ALIAS_TAGS: List<Int> =
            listOf(
                TastyFormat.TYPEDEF(),
                TastyFormat.APPLIEDtpt(), // Function1[Int, String]
                TastyFormat.TYPEREF(), // Function1 tycon (real scalac: scala.Function1)
                TastyFormat.SHAREDtype(), // Function1's `scala` qualifier, interned earlier
                TastyFormat.IDENTtpt(), // Int arg (written identifier sugar)
                TastyFormat.TYPEREF(),
                TastyFormat.TERMREFpkg(), // `scala`
                TastyFormat.IDENTtpt(), // String arg
                TastyFormat.TYPEREF(),
                TastyFormat.TERMREF(), // Predef
                TastyFormat.SHAREDtype(), // java.lang, interned earlier
            )
    }

    @Test
    fun `a package-level monomorphic type alias pickles as a bare TYPEDEF inside the file's package module`() {
        val c = compile("Alias.scala", ALIAS_SOURCE, "kettle/ref/Alias\$package.tasty")

        val alias = findNamed(c.root, TastyFormat.TYPEDEF(), "Name")

        // The property that makes it an alias rather than a class: no TEMPLATE anywhere in its subtree.
        val hasTemplate = descendants(alias).any { it.tag == TastyFormat.TEMPLATE() }
        assertFalse(
            hasTemplate,
            "a type alias TYPEDEF must carry NO TEMPLATE node (that is what distinguishes it from a class):\n" +
                render(alias),
        )
        assertEquals(
            MONOMORPHIC_ALIAS_HAS_NO_TEMPLATE,
            !hasTemplate,
            "recorded finding drifted: monomorphic alias no-TEMPLATE property",
        )

        assertEquals(
            MONOMORPHIC_ALIAS_TAGS,
            flatTags(alias),
            "real-scalac monomorphic package-level type-alias TYPEDEF shape drifted:\n" + render(alias),
        )

        // Membership: is `Name` a child of the Alias$package$ module-class TEMPLATE, or a direct PACKAGE child?
        val enclosingTypeDef =
            descendants(c.root).firstOrNull { td ->
                td.tag == TastyFormat.TYPEDEF() &&
                    td.children.any { tmpl ->
                        tmpl.tag == TastyFormat.TEMPLATE() &&
                            tmpl.children.any { it.tag == TastyFormat.TYPEDEF() && it.name == "Name" }
                    }
            }
        val livesInModule = enclosingTypeDef != null && enclosingTypeDef.name == PACKAGE_MODULE_NAME
        val directPackageChild = c.root.children.any { it.tag == TastyFormat.TYPEDEF() && it.name == "Name" }
        assertTrue(
            livesInModule || directPackageChild,
            "could not locate the `Name` TYPEDEF either in the $PACKAGE_MODULE_NAME module TEMPLATE or as a " +
                "direct PACKAGE child:\n" + render(c.root),
        )
        assertEquals(
            PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE,
            livesInModule,
            "MEASURED package-level alias membership drifted from the frozen constant — this is 12-02's " +
                "load-bearing input (livesInModule=$livesInModule, directPackageChild=$directPackageChild):\n" +
                render(c.root),
        )
    }

    @Test
    fun `a function-type alias pickles its RHS as an applied FunctionN type`() {
        val c = compile("Alias.scala", ALIAS_SOURCE, "kettle/ref/Alias\$package.tasty")

        val alias = findNamed(c.root, TastyFormat.TYPEDEF(), "F")

        assertEquals(
            FUNCTION_TYPE_ALIAS_TAGS,
            flatTags(alias),
            "real-scalac function-type-alias TYPEDEF shape drifted:\n" + render(alias),
        )

        val functionNode = descendants(alias).firstOrNull { it.name?.startsWith("Function") == true }
        assertTrue(
            functionNode != null,
            "expected a node whose name starts with `Function` in the function-type-alias RHS " +
                "(real scalac writes `scala.Function1`; Kettle will write `kotlin.jvm.functions.Function1`):\n" +
                render(alias),
        )
    }

    @Test
    fun `a bare top-level type alias is transparent to Mirror derivation and to pattern matching`() {
        val out = Files.createTempDirectory("kettle-typealias-transparency")
        val result =
            ScalaOracle.compile(
                mapOf(
                    "Transparency.scala" to
                        //language=Scala
                        """
                        package kettle.ref

                        case class Box(x: Int)

                        type B = Box

                        object AliasProbe:
                          def run: String =
                            val m = summon[scala.deriving.Mirror.ProductOf[B]]
                            val built = m.fromProduct(Tuple1(9)).asInstanceOf[Box]
                            val b: B = Box(7)
                            val matched = b match { case Box(v) => v }
                            matched.toString + "|" + built.x.toString
                        """.trimIndent(),
                ),
                out,
                options = listOf("-Werror"),
            )
        assertTrue(
            result.success,
            "real scalac rejected Mirror/match through a top-level type alias — the phase's whole " +
                "\"cheap additive construct\" premise would be wrong. Compiler output:\n" + result.output,
        )
        val invoked = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.AliasProbe", "run")
        assertEquals(
            "7|9",
            invoked,
            "expected the alias to be transparent to both `match` and `Mirror`; got: $invoked",
        )
    }
}
