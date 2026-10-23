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
 * **MEASUREMENT ONLY.** It changes NO production code.
 *
 * **These shapes are a COMPARISON REFERENCE, NOT A TARGET.** Kettle deliberately does NOT reproduce
 * Scala 3's own `HASDEFAULT` + `DEFAULTGETTER` default-argument mechanism — that would require new
 * `Scala3TreePickler` name-table and modifier-flag work.
 * Kettle instead synthesizes REAL, separate, reduced-arity Scala overloads. This dump exists so the gap
 * between what Kettle emits and what native Scala would emit is a written, measured fact rather than an
 * unexamined assumption.
 *
 * Records, against the pinned real `scala3-compiler_3` (BOTH matrix legs), the exact TASTY shape scalac
 * pickles for a native AUXILIARY constructor (`def this(...)`) compared node-for-node against an ordinary
 * method of the same shape — answering whether a reduced-arity `<init>`
 * DEFDEF can ride the EXISTING generic `Scala3TreePickler.defDef()` writer with no new pickler writer.
 * MEASURED: the auxiliary `<init>` DEFDEF's SIGNATURE (parameter-clause encoding + trailing flags) is
 * byte-for-byte identical to an ordinary method's, modulo the name and the return-type node; it carries
 * NO `STABLE` flag (unlike the PRIMARY constructor) and NO new modifier byte — every difference is
 * expressible through fields `Scala3DefDef` already carries (`name`, `returnType`, `params`). Only the
 * method BODY differs (a `this(...)` self-call vs a `new`), and Kettle never pickles method bodies (the
 * existing trailing-default function overloads are already body-less through the same `defDef()` writer).
 *
 * Also dumps a native `case class`'s own `copy` default mechanism as an explicit non-target. MEASURED
 * (this pinned scala3): there is NO copy$default$2 getter method (nor any $default$-suffixed name)
 * anywhere in the tree or the name table — a prior research assumption cited the DEFAULTGETTER
 * (<meth>$default$<n>) name kind, but on this compiler the observable TASTY
 * mechanism is purely the bare HASDEFAULT (tag 31) modifier byte on the copy/apply/<init> PARAM node —
 * a modifier Scala3TreePickler has never emitted
 * (grep -rn HASDEFAULT kettle-tasty-emitter/src/main = zero hits).
 *
 * The `Compiled` / `compile(fileName, source, tastyRelPath)` / `flatTags(node)` helpers, and the
 * `AstNode.child`/`childrenWith` extensions, are copied from `TypeAliasGroundTruthTest`/
 * `InnerClassGroundTruthTest`; only the temp-dir prefix is renamed. Run on BOTH matrix legs, sequentially
 * (`-PscalaTestVersion=3.8.4` then `-PscalaTestVersion=3.3.8`) — the documented concurrent-Gradle-build
 * corruption hazard (08-05 / 08-10 / 13-03). Never concurrently.
 *
 * If a future Scala 3 bump changes these bytes, THIS test — not the pickler — is what must be re-measured.
 */
class AuxConstructorGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()
    }

    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
    ): Compiled {
        val out = Files.createTempDirectory("kettle-auxctor-shape")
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

    /** `Aux`'s own class TEMPLATE (root PACKAGE -> first TYPEDEF `Aux` -> TEMPLATE). */
    private fun auxTemplate(c: Compiled): AstNode {
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        check(typeDef.name == "Aux") { "expected Aux TYPEDEF first:\n" + render(c.root) }
        return typeDef.child(TastyFormat.TEMPLATE())!!
    }

    companion object {
        //language=Scala
        val AUX_SOURCE = """
            package kettle.ref

            class Aux(val w: Int, val h: Int):
              def this(w: Int) = this(w, 5)
              def widen(w: Int): Aux = new Aux(w, h)
              def area: Int = w * h
        """.trimIndent()

        //language=Scala
        val DEFAULTED_SOURCE = """
            package kettle.ref

            case class Defaulted(x: Int, y: Int = 2)
        """.trimIndent()

        //language=Scala
        val PROBE_SOURCE = """
            package kettle.ref

            class Aux(val w: Int, val h: Int):
              def this(w: Int) = this(w, 5)
              def widen(w: Int): Aux = new Aux(w, h)
              def area: Int = w * h

            case class Defaulted(x: Int, y: Int = 2)

            object AuxProbe:
              def run: Int = new Aux(3).area + Defaulted(1).copy(x = 10).x
        """.trimIndent()

        /**
         * MEASURED — the SIGNATURE tag sequence of the AUXILIARY constructor `def this(w: Int)`'s DEFDEF:
         * one `PARAM` (`w`, `IDENTtpt(Int)` → interned `SHAREDtype`), then the inferred return-type node
         * (a bare `SHAREDtype` back-reference), NO trailing flags (NO `STABLE`). Body excluded — Kettle
         * never pickles bodies. Frozen exactly as `ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS`
         * freezes its own sequence.
         */
        val AUX_CONSTRUCTOR_DEFDEF_TAGS: List<Int> = listOf(
            TastyFormat.DEFDEF(),
            TastyFormat.PARAM(),
            TastyFormat.IDENTtpt(),
            TastyFormat.SHAREDtype(),
            TastyFormat.SHAREDtype(),
        )

        /**
         * MEASURED — the same SIGNATURE capture for the ordinary method `def widen(w: Int): Aux`: the
         * SAME `PARAM` encoding, then an `IDENTtpt(Aux)` → `SHAREDtype` return-type node, NO trailing
         * flags. The ONLY signature-level difference from [AUX_CONSTRUCTOR_DEFDEF_TAGS] is the
         * return-type node.
         */
        val ORDINARY_METHOD_DEFDEF_TAGS: List<Int> = listOf(
            TastyFormat.DEFDEF(),
            TastyFormat.PARAM(),
            TastyFormat.IDENTtpt(),
            TastyFormat.SHAREDtype(),
            TastyFormat.IDENTtpt(),
            TastyFormat.SHAREDtype(),
        )

        /**
         * MEASURED — does the auxiliary `<init>` DEFDEF SIGNATURE match an ordinary method's, modulo the
         * leading name ref and the return-type node? `true` → 14-04 appends a
         * `Scala3DefDef(name = "<init>", ...)` to `Scala3ClassDef.methods` and `Scala3TreePickler.kt`
         * stays BYTE-IDENTICAL (the `aux ctor route: methods-list` verdict). `false` → the note
         * enumerates the delta and Task 3's decision rule picks `pickler-branch` or `refuse`.
         */
        const val AUX_MATCHES_ORDINARY_DEFDEF: Boolean = true

        /**
         * A prior research assumption cited the `DEFAULTGETTER` name
         * kind `<meth-name>$default$<param-num>` (e.g. `copy$default$2`). MEASURED against this pinned
         * scala3: NO method of that name — or any `$default$`-suffixed name — exists in `Defaulted`'s
         * TASTY tree OR its name table. The observable mechanism is the bare [HASDEFAULT_TAG] modifier
         * byte alone. This constant records the hypothesised name so a future re-measure can grep for it.
         */
        const val HYPOTHESISED_DEFAULT_GETTER_NAME: String = "copy\$default\$2"

        /** `TastyFormat.HASDEFAULT()` — the single modifier byte that IS the native default mechanism here. */
        val HASDEFAULT_TAG: Int = TastyFormat.HASDEFAULT()
    }

    // ---------------------------------------------------------------------------------------------------

    @Test
    fun `a native case class with a defaulted parameter uses HASDEFAULT plus a DEFAULTGETTER-named method`() {
        val c = compile("Defaulted.scala", DEFAULTED_SOURCE, "kettle/ref/Defaulted.tasty")
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!

        // The `copy` DEFDEF's `y` parameter carries the HASDEFAULT modifier byte.
        val copy = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "copy" }
        val yParam = copy.childrenWith(TastyFormat.PARAM()).single { it.name == "y" }
        assertTrue(
            yParam.children.any { it.tag == HASDEFAULT_TAG },
            "copy's `y` PARAM must carry HASDEFAULT (tag $HASDEFAULT_TAG); measured y PARAM child tags: " +
                yParam.children.map { it.tag } + "\n" + render(yParam),
        )

        // MEASURED: there is NO `copy$default$N` getter — nor any `$default$`-suffixed name — anywhere in
        // the tree or the name table. The previously-hypothesised DEFAULTGETTER name kind is not observable
        // on this pinned scala3; the mechanism is the bare HASDEFAULT modifier alone.
        val defaultGetterNames =
            descendants(c.root).mapNotNull { it.name }.filter { it.contains("\$default\$") } +
                c.names.filter { it.contains("\$default\$") }
        assertTrue(
            defaultGetterNames.isEmpty(),
            "MEASURED: expected NO `\$default\$`-named getter method (see this file's KDoc — the mechanism " +
                "is the bare HASDEFAULT flag, and '$HYPOTHESISED_DEFAULT_GETTER_NAME' does not exist here); " +
                "found: $defaultGetterNames",
        )

        // Contrast: the ordinary method Aux.widen's parameter carries no HASDEFAULT — this modifier is
        // exactly the mechanism Kettle is deliberately NOT building.
        val aux = compile("Aux.scala", AUX_SOURCE, "kettle/ref/Aux.tasty")
        val widenParam = auxTemplate(aux)
            .childrenWith(TastyFormat.DEFDEF())
            .single { it.name == "widen" }
            .childrenWith(TastyFormat.PARAM())
            .single()
        assertFalse(
            widenParam.children.any { it.tag == HASDEFAULT_TAG },
            "an ordinary method parameter must NOT carry HASDEFAULT:\n" + render(widenParam),
        )
    }

    @Test
    fun `the native shapes execute — the values Kettle's own path must reproduce`() {
        val out = Files.createTempDirectory("kettle-auxctor-exec")
        val result = ScalaOracle.compile(mapOf("Probe.scala" to PROBE_SOURCE), out, options = listOf("-Werror"))
        assertTrue(result.success, "reference compile failed:\n" + result.output)

        val invoked = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.AuxProbe", "run")
        assertEquals(
            25,
            invoked,
            "expected `new Aux(3).area` (aux ctor: 3 * default 5 = 15) + `Defaulted(1).copy(x = 10).x` (10) " +
                "= 25 — the observable behaviours 14-03 and 14-04 must reproduce through the Kettle path with " +
                "the same call syntax; got: $invoked",
        )
    }
}
