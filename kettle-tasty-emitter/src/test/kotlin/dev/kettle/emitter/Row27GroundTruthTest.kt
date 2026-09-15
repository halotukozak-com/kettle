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
 * **MEASUREMENT ONLY — this file carries NO requirement ID (not even GENINFER-01).**
 *
 * Records, against the pinned real `scala3-compiler_3` in this repo, the exact TASTY shape scalac itself
 * pickles for a generic class's primary-constructor type-parameter clause. This is the target shape for
 * Phase 16 / GENINFER-02. The current (broken) inference behaviour is PINNED by the KDoc + three tests of
 * `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt`.
 *
 * ### What this measurement actually found (2026-08-30, both matrix legs)
 *
 * The pre-spike hypothesis (11-RESEARCH.md § "What is already known", and the acceptance test's own KDoc)
 * was that real scalac pickles the primary constructor's type-parameter clause as a **`SHAREDtype`**
 * address back-reference to the class-level `TYPEPARAM`. **That is wrong.** Real scalac writes:
 *
 * ```
 * DEFDEF(130) name="<init>"
 *   TYPEPARAM(133) name="T"            <- a FRESH TYPEPARAM node, exactly like a generic method's own
 *     TYPEBOUNDStpt(164)                  (Kettle's constructorLevelTypeParam already writes this shape)
 *   PARAM(134) name="x"
 *     IDENTtpt(111) name="T"
 *       TYPEREFdirect(63)             <- the reference to T is a LOCAL-SYMBOL ADDRESS, not a by-name chain
 *   TYPEREF Unit
 *   STABLE
 * ```
 *
 * So the primary constructor is pickled **exactly like a generic method** (`fun <T> ...`): a fresh
 * `TYPEPARAM` node, and every reference to that parameter inside the constructor is a `TYPEREFdirect`
 * byte-address reference to the constructor's own type-parameter symbol — the *same* address-bookkeeping
 * mechanism 08-06 already added for method type parameters (`Scala3TreePickler.defDef` /
 * `selfReference` / `Picked` / `Patch` / `resolvePatches`), resolved DEFDEF-locally at `pickle()`'s single
 * top-level resolution point.
 *
 * Kettle's `Scala3TreePickler.primaryConstructor` instead writes the value-parameter type via
 * `identTpt(param.type, cls)`, which for a class type parameter resolves through the owner-qualified
 * by-name chain `IDENTtpt(T) -> TYPEREF T -> THIS -> TYPEREF Box -> TERMREFpkg <pkg>` — i.e. the constructor
 * parameter's type is the class *member* projection `Box#T`, not the constructor's own type parameter. That
 * is the measured root cause of `Found: Circle, Required: Nothing & Box#T`.
 *
 * The fix is therefore NOT the "genuine architectural departure from Invariant 1" the research feared: it
 * is the existing DEFDEF-local 08-06 machinery applied to `primaryConstructor` (give it a
 * `patchScopeCounter` scope, write its `typeParams` as labelled `Picked`s, thread its value-parameter types
 * through `selfAwareTpt`). No cross-`TEMPLATE`/`DEFDEF` address bookkeeping is required. Task 2's prototype
 * validates this.
 *
 * The `Compiled` / `compile` / `flatTags` / `defDefNamed` helpers are copied verbatim from
 * `ArrowShapeGroundTruthTest`; only the temp-dir prefix is renamed.
 *
 * Run on BOTH matrix legs independently (`-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.8.4`,
 * sequentially — the documented concurrent-Gradle-build corruption hazard, 08-05 / 08-10).
 *
 * Caveat (documented in `support/AstDecoder.kt`): for a `SHAREDtype` node the nat is a BYTE ADDRESS into
 * the `ASTs` section, not a name-table ref — `AstNode.name` is meaningless there; read `AstNode.nameRef`.
 */
class Row27GroundTruthTest {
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
        val out = Files.createTempDirectory("kettle-row27-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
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

    /** Depth-first search for the single DEFDEF named [defName] anywhere in [roots]. */
    private fun defDefNamed(roots: List<AstNode>, defName: String): AstNode {
        val found = mutableListOf<AstNode>()

        fun visit(n: AstNode) {
            if (n.tag == TastyFormat.DEFDEF() && n.name == defName) found += n
            n.children.forEach(::visit)
        }
        roots.forEach(::visit)
        return found.singleOrNull() ?: error("expected exactly one DEFDEF named '$defName', found ${found.size}")
    }

    /** Leading children of a constructor DEFDEF that sit in type-parameter-clause position. */
    private fun typeParamClause(ctor: AstNode): List<AstNode> = ctor.children.takeWhile {
        it.tag ==
            TastyFormat.TYPEPARAM() ||
            it.tag == TastyFormat.SHAREDtype()
    }

    @Test
    fun `the primary constructor of a native generic class carries a FRESH TYPEPARAM, not a SHAREDtype`() {
        val c = compile("Box.scala", "package k\nclass Box[T](val x: T)\n", "k/Box.tasty")
        val ctor = defDefNamed(c.tree, "<init>")

        val clause = ctor.children.first {
            it.tag == TastyFormat.TYPEPARAM() || it.tag == TastyFormat.SHAREDtype()
        }
        assertEquals(
            TastyFormat.TYPEPARAM(),
            clause.tag,
            "MEASURED: real scalac writes a FRESH TYPEPARAM in the primary ctor (like a generic method), " +
                "NOT the SHAREDtype the research hypothesised. clause tag=${clause.tag}\n" +
                AstDecoder.render(c.asts, c.names),
        )

        // The reference to T from the ctor's value parameter is a LOCAL-SYMBOL byte-address reference
        // (TYPEREFdirect) to the ctor's own type parameter — the exact 08-06 mechanism, DEFDEF-local.
        val paramX = ctor.children.first { it.tag == TastyFormat.PARAM() && it.name == "x" }
        assertTrue(
            flatTags(paramX).contains(TastyFormat.TYPEREFdirect()),
            "MEASURED: the ctor value param's type references T via TYPEREFdirect (a local-symbol address), " +
                "not an owner-qualified by-name chain:\n" + AstDecoder.render(c.asts, c.names),
        )

        // SHAREDtype still appears in the unit, but only as interned-type de-duplication (the Nothing/Any
        // bounds), never for the type-parameter clause itself.
        assertTrue(
            flatTags(c.root).contains(TastyFormat.SHAREDtype()),
            "expected SHAREDtype somewhere in the unit (interned bound types):\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `a two-parameter native generic class carries TWO fresh TYPEPARAMs in its primary constructor`() {
        val c = compile("Pair.scala", "package k\nclass Pair[A, B](val a: A, val b: B)\n", "k/Pair.tasty")
        val ctor = defDefNamed(c.tree, "<init>")
        val clause = typeParamClause(ctor)

        val fresh = clause.count { it.tag == TastyFormat.TYPEPARAM() }
        val shared = clause.count { it.tag == TastyFormat.SHAREDtype() }
        assertEquals(
            2,
            fresh,
            "expected exactly two FRESH TYPEPARAM nodes (one per class type parameter) in the ctor's " +
                "type-parameter clause:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertEquals(
            0,
            shared,
            "expected ZERO SHAREDtype nodes in the ctor's type-parameter clause position:\n" +
                AstDecoder.render(c.asts, c.names),
        )

        for (name in listOf("a", "b")) {
            val param = ctor.children.first { it.tag == TastyFormat.PARAM() && it.name == name }
            assertTrue(
                flatTags(param).contains(TastyFormat.TYPEREFdirect()),
                "ctor value param '$name' must reference its class type parameter via TYPEREFdirect:\n" +
                    AstDecoder.render(c.asts, c.names),
            )
        }
    }

    @Test
    fun `records the ctor TYPEPARAM shape and TYPEREFdirect usage for the verdict document`() {
        val c = compile("Box.scala", "package k\nclass Box[T](val x: T)\n", "k/Box.tasty")
        val ctor = defDefNamed(c.tree, "<init>")
        val clause = typeParamClause(ctor).first()
        val render = AstDecoder.render(c.asts, c.names)
        val scalaVersion = System.getProperty("kettle.scalaTestVersion") ?: "<unset: default leg>"
        println(
            buildString {
                appendLine("==== Row27GroundTruthTest measurement (paste into 11-ROW-27-VERDICT.md) ====")
                appendLine("scala compiler leg: $scalaVersion")
                appendLine("class Box[T](val x: T)")
                appendLine(
                    "primary-ctor type-param clause node: tag=${clause.tag} (${clause.tagName})  [expected TYPEPARAM=133]",
                )
                appendLine("ctor value-param type references T via: TYPEREFdirect (local-symbol byte address)")
                appendLine("SHAREDtype in unit: only for interned bound types, NOT the type-param clause")
                appendLine("(the decoder does not expose the class-level TYPEPARAM's absolute byte offset;")
                appendLine(" the exact TYPEREFdirect target byte is confirmed empirically by the Task 2 prototype)")
                appendLine("---- full ASTs render ----")
                append(render)
                appendLine("==== end measurement ====")
            },
        )
        assertTrue(render.contains("TYPEREFdirect"), "expected a TYPEREFdirect node in the render:\n" + render)
        assertTrue(render.contains("SHAREDtype"), "expected a SHAREDtype node in the render:\n" + render)
    }
}
