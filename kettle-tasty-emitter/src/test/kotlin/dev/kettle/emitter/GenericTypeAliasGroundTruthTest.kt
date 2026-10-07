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
import java.nio.file.Path

/**
 * **MEASUREMENT ONLY.** Zero production-source changes.
 *
 * Pins, against the pinned real `scala3-compiler_3`, the two TASTY shapes `KotlinToScala3Mapper.kt`'s
 * `KTypeAliasDecl.map` currently refuses outright for lack of measurement: a GENERIC top-level `type`
 * alias declaration (`type AtomicRef[T] = ...`), and a NAME-BASED (separately-compiled) use-site
 * reference to it, both same-package and cross-package. These are the target shapes KMP-05's pickler
 * work (plans 71-03..71-05) must reproduce — see `71-02-SUMMARY.md`'s `GT-*` lines.
 *
 * `Compiled` / `compile` / `flatTags` / `descendants` / `findNamed` / `render` are copied from
 * `TypeAliasGroundTruthTest` (only the temp-dir prefix is renamed; `compile` additionally gained an
 * `extraClasspath` parameter so a second file can be compiled, separately, against the first's TASTY
 * output), per this project's own established convention for this exact recipe.
 *
 * ### Measured highlight: the alias name survives a separately-compiled, same-package use site
 *
 * `newRef`'s return type (`AtomicRef[T]`, [GENERIC_ALIAS_REF_TAGS]) pickles as `IDENTtpt "AtomicRef" ->
 * TYPEREF "AtomicRef" -> TERMREF "Atomics$package"` — real scalac keeps the alias's OWN name at this
 * use site, prefixed through the declaring file's `$package` module value, rather than expanding to
 * `AtomicReference`. A cross-package reference ([ALIAS_REF_PREFIX_CROSS_PACKAGE]) instead resolves
 * through a bare qualified `SELECTtpt "AtomicRef" -> SELECT "ref" -> TERMREFpkg "kettle"` chain, with no
 * `$package` module mention at all — Scala's package-object members are visible as ordinary members of
 * the enclosing package itself.
 */
class GenericTypeAliasGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()
    }

    /** Compiles [source] (optionally against [extraClasspath]) and decodes the ASTs at [tastyRelPath]. */
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
        extraClasspath: List<Path> = emptyList(),
        options: List<String> = emptyList(),
    ): Compiled {
        val out = Files.createTempDirectory("kettle-generic-alias-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out, extraClasspath = extraClasspath, options = options)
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

    /** `true` if [root]'s subtree contains a `TERMREF` to some file's own `<File>$package` module value. */
    private fun referencesPackageModule(root: AstNode): Boolean =
        descendants(root).any { it.tag == TastyFormat.TERMREF() && it.name?.endsWith("\$package") == true }

    private fun tagNames(tags: List<Int>): String = tags.joinToString(",") { TastyFormat.astTagToString(it) }

    companion object {
        //language=Scala
        private val ALIAS_DECL_SOURCE = """
            package kettle.ref

            type AtomicRef[T] = java.util.concurrent.atomic.AtomicReference[T]
            type Lock = java.util.concurrent.locks.ReentrantLock
        """.trimIndent()

        //language=Scala
        private val USE_SOURCE = """
            package kettle.ref

            def newRef[T](initial: T): AtomicRef[T] = new java.util.concurrent.atomic.AtomicReference[T](initial)
            def newLock(): Lock = new java.util.concurrent.locks.ReentrantLock()
        """.trimIndent()

        //language=Scala
        private val OTHER_PACKAGE_USE_SOURCE = """
            package kettle.other

            def otherRef(): kettle.ref.AtomicRef[String] = new java.util.concurrent.atomic.AtomicReference[String]("x")
        """.trimIndent()

        /**
         * `type AtomicRef[T] = java.util.concurrent.atomic.AtomicReference[T]`'s `TYPEDEF` subtree,
         * preorder-flattened. Real scalac: a `LAMBDAtpt` body (`TYPEPARAM T` with a `Nothing..Any`
         * `TYPEBOUNDStpt`, then an `APPLIEDtpt` applying the real `AtomicReference` to `T`).
         */
        val GENERIC_ALIAS_TAGS: List<Int> = listOf(
            TastyFormat.TYPEDEF(),
            TastyFormat.LAMBDAtpt(),
            TastyFormat.TYPEPARAM(),
            TastyFormat.TYPEBOUNDStpt(),
            TastyFormat.TYPEREF(), // Nothing (lower bound)
            TastyFormat.SHAREDtype(),
            TastyFormat.TYPEREF(), // Any (upper bound)
            TastyFormat.SHAREDtype(),
            TastyFormat.APPLIEDtpt(),
            TastyFormat.SELECTtpt(), // AtomicReference
            TastyFormat.SELECT(), // atomic
            TastyFormat.SELECT(), // concurrent
            TastyFormat.SELECT(), // util
            TastyFormat.TERMREFpkg(), // java
            TastyFormat.IDENTtpt(), // T (the applied argument)
            TastyFormat.TYPEREFdirect(),
        )

        /**
         * `newRef`'s return-type tree (`AtomicRef[T]`) in a separately-compiled, SAME-package use site,
         * preorder-flattened. Real scalac keeps the alias's own name: `IDENTtpt AtomicRef -> TYPEREF
         * AtomicRef -> TERMREF Atomics$package` (the declaring file's own package-module value), never
         * expanding to `AtomicReference`.
         */
        val GENERIC_ALIAS_REF_TAGS: List<Int> = listOf(
            TastyFormat.APPLIEDtpt(),
            TastyFormat.IDENTtpt(), // AtomicRef
            TastyFormat.TYPEREF(),
            TastyFormat.TERMREF(), // Atomics$package
            TastyFormat.SHAREDtype(),
            TastyFormat.IDENTtpt(), // T
            TastyFormat.SHAREDtype(),
        )

        /**
         * `newLock`'s return-type tree (`Lock`, the monomorphic sibling alias) at the same separately-
         * compiled use site. Its own package-module prefix is already interned by [GENERIC_ALIAS_REF_TAGS]
         * (same file, same `Atomics$package` owner), so it pickles as a bare `TYPEREF -> SHAREDtype`.
         */
        val MONO_ALIAS_REF_TAGS: List<Int> = listOf(
            TastyFormat.IDENTtpt(),
            TastyFormat.TYPEREF(),
            TastyFormat.SHAREDtype(),
        )

        /**
         * Same-package generic-alias reference prefix: a `TYPEREF` through a `TERMREF` to the declaring
         * file's own `Atomics$package` module value. Pinned as `"package-module"` (the alternative,
         * `"package"`, is a bare `TERMREFpkg` with no module mention — see
         * [ALIAS_REF_PREFIX_CROSS_PACKAGE]).
         */
        const val ALIAS_REF_PREFIX: String = "package-module"

        /**
         * Cross-package generic-alias reference prefix: real scalac resolves `kettle.ref.AtomicRef` as a
         * bare qualified `SELECTtpt AtomicRef -> SELECT ref -> TERMREFpkg kettle` chain — Scala's own
         * package-object members are visible as ordinary members of the enclosing package, so no
         * `Atomics$package` module mention appears anywhere in this shape.
         */
        const val ALIAS_REF_PREFIX_CROSS_PACKAGE: String = "package"
    }

    @Test
    fun `a generic top-level type alias pickles as a TYPEDEF with a LAMBDAtpt body inside the file's package module`() {
        val c = compile("Atomics.scala", ALIAS_DECL_SOURCE, "kettle/ref/Atomics\$package.tasty")
        val alias = findNamed(c.root, TastyFormat.TYPEDEF(), "AtomicRef")
        println("[GenericTypeAliasGroundTruthTest] MEASURED GENERIC_ALIAS_TAGS render:\n" + render(alias))
        println("[GenericTypeAliasGroundTruthTest] GT-GENERIC-ALIAS-DECL: " + tagNames(flatTags(alias)))

        assertEquals(
            GENERIC_ALIAS_TAGS,
            flatTags(alias),
            "real-scalac generic package-level type-alias TYPEDEF shape drifted:\n" + render(alias),
        )

        val enclosingTypeDef = descendants(c.root).firstOrNull { td ->
            td.tag == TastyFormat.TYPEDEF() &&
                td.children.any { tmpl ->
                    tmpl.tag == TastyFormat.TEMPLATE() &&
                        tmpl.children.any { it.tag == TastyFormat.TYPEDEF() && it.name == "AtomicRef" }
                }
        }
        assertTrue(
            enclosingTypeDef != null && enclosingTypeDef.name == "Atomics\$package\$",
            "the generic alias TYPEDEF must sit inside the Atomics\$package\$ module-class TEMPLATE, " +
                "like the monomorphic case:\n" + render(c.root),
        )
    }

    @Test
    fun `a name-based same-package use-site reference to the generic and monomorphic aliases is measured`() {
        val decl = compile("Atomics.scala", ALIAS_DECL_SOURCE, "kettle/ref/Atomics\$package.tasty")
        val use = compile(
            "Use.scala",
            USE_SOURCE,
            "kettle/ref/Use\$package.tasty",
            extraClasspath = listOf(decl.outDir),
        )

        val newRef = findNamed(use.root, TastyFormat.DEFDEF(), "newRef")
        val newRefReturnTpt = newRef.children.first { it.tag == TastyFormat.APPLIEDtpt() }
        println("[GenericTypeAliasGroundTruthTest] MEASURED newRef return-type subtree:\n" + render(newRefReturnTpt))
        println("[GenericTypeAliasGroundTruthTest] GT-ALIAS-REF-SHAPE: " + tagNames(flatTags(newRefReturnTpt)))
        assertEquals(
            GENERIC_ALIAS_REF_TAGS,
            flatTags(newRefReturnTpt),
            "real-scalac same-package name-based generic-alias use-site reference shape drifted:\n" +
                render(newRefReturnTpt),
        )

        val newLock = findNamed(use.root, TastyFormat.DEFDEF(), "newLock")
        val newLockReturnTpt = newLock.children.first { it.tag == TastyFormat.IDENTtpt() }
        println("[GenericTypeAliasGroundTruthTest] MEASURED newLock return-type subtree:\n" + render(newLockReturnTpt))
        assertEquals(
            MONO_ALIAS_REF_TAGS,
            flatTags(newLockReturnTpt),
            "real-scalac same-package name-based monomorphic-alias use-site reference shape drifted:\n" +
                render(newLockReturnTpt),
        )

        val measuredPrefix = if (referencesPackageModule(newRefReturnTpt)) "package-module" else "package"
        println("[GenericTypeAliasGroundTruthTest] GT-ALIAS-REF-PREFIX: $measuredPrefix")
        assertEquals(
            ALIAS_REF_PREFIX,
            measuredPrefix,
            "MEASURED same-package alias-reference prefix drifted from the frozen constant:\n" + render(newRefReturnTpt),
        )
    }

    @Test
    fun `a name-based cross-package use-site reference to the generic alias is measured`() {
        val decl = compile("Atomics.scala", ALIAS_DECL_SOURCE, "kettle/ref/Atomics\$package.tasty")
        val other = compile(
            "Other.scala",
            OTHER_PACKAGE_USE_SOURCE,
            "kettle/other/Other\$package.tasty",
            extraClasspath = listOf(decl.outDir),
        )

        val otherRef = findNamed(other.root, TastyFormat.DEFDEF(), "otherRef")
        println("[GenericTypeAliasGroundTruthTest] MEASURED otherRef DEFDEF render:\n" + render(otherRef))

        val measuredPrefix = if (referencesPackageModule(otherRef)) "package-module" else "package"
        println("[GenericTypeAliasGroundTruthTest] GT-ALIAS-REF-PREFIX-CROSS-PACKAGE: $measuredPrefix")
        assertEquals(
            ALIAS_REF_PREFIX_CROSS_PACKAGE,
            measuredPrefix,
            "MEASURED cross-package alias-reference prefix drifted from the frozen constant:\n" + render(otherRef),
        )
    }

    @Test
    fun `the generic alias is transparent to a real set-then-get round trip through a separately-compiled use site`() {
        val decl = compile("Atomics.scala", ALIAS_DECL_SOURCE, "kettle/ref/Atomics\$package.tasty")
        val use = compile(
            "Use.scala",
            USE_SOURCE,
            "kettle/ref/Use\$package.tasty",
            extraClasspath = listOf(decl.outDir),
        )

        val probeOut = Files.createTempDirectory("kettle-generic-alias-probe")
        val result = ScalaOracle.compile(
            mapOf(
                "AliasProbe.scala" to
                    //language=Scala
                    """
                    package kettle.ref

                    object AliasProbe:
                      def run: String =
                        val r: kettle.ref.AtomicRef[String] = kettle.ref.newRef("a")
                        r.set("b")
                        r.get()
                    """.trimIndent(),
            ),
            probeOut,
            extraClasspath = listOf(decl.outDir, use.outDir),
            options = listOf("-Werror"),
        )
        assertTrue(
            result.success,
            "real scalac rejected a set-then-get round trip through the generic alias. Compiler output:\n" + result.output,
        )
        val invoked = ScalaOracle.invokeObjectMethod(listOf(probeOut, decl.outDir, use.outDir), "kettle.ref.AliasProbe", "run")
        assertEquals("b", invoked, "expected the generic alias to be transparent end-to-end; got: $invoked")
    }
}
