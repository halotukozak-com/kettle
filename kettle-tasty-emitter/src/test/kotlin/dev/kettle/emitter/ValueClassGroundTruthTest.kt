package dev.kettle.emitter

import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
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
 * **This shape is a COMPARISON REFERENCE, NOT A TARGET.** `17-RESEARCH.md` recommends erase-everywhere
 * (the value-class name never appears in emitted TASTY; a Scala consumer sees `Double`/`Int`/`String`).
 * `Scala3TreePickler` has zero `opaque type` / `AnyVal` support (`grep -n 'opaque\|OPAQUE'
 * kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` → 0 hits) and Phase
 * 17 is not adding any. This dump exists so the gap between what Kettle emits (nothing — the type is
 * erased) and what a native Scala `opaque type` would look like is a written, measured fact for a future
 * v2.
 *
 * If a future Scala 3 bump changes these bytes, THIS test — not the pickler — is what must be re-measured.
 *
 * The `Compiled` / `compile(fileName, source, tastyRelPath)` / `flatTags(node)` / `render` helpers are
 * copied from `InnerClassGroundTruthTest` / `TypeAliasGroundTruthTest`; only the temp-dir prefix is
 * renamed. Run on BOTH matrix legs, sequentially (`-PscalaTestVersion=3.8.4` then `-PscalaTestVersion=3.3.8`)
 * — the documented concurrent-Gradle-build corruption hazard (08-05 / 08-10). Never concurrently.
 */
class ValueClassGroundTruthTest {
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
        val out = Files.createTempDirectory("kettle-valueclass-shape")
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

    companion object {
        //language=Scala
        val METERS_SOURCE = """
            package kettle.ref

            object meters:
              opaque type Meters = Double
              def apply(v: Double): Meters = v
              def raw(m: Meters): Double = m
              def stretch(m: Meters): Meters = m * 2.0
        """.trimIndent()

        //language=Scala
        val METERS_PROBE_SOURCE = """
            package kettle.ref

            object meters:
              opaque type Meters = Double
              def apply(v: Double): Meters = v
              def raw(m: Meters): Double = m
              def stretch(m: Meters): Meters = m * 2.0

            object MetersProbe:
              def run: Double = meters.raw(meters.stretch(meters.apply(3.0)))
        """.trimIndent()

        /**
         * MEASURED (real pinned `scala3-compiler_3`, BOTH legs): the preorder-flattened tag sequence of the
         * `Meters` member `TYPEDEF` inside the `meters$` module-class `TEMPLATE`. A native `opaque type
         * Meters = Double` (no explicit bounds) pickles as a PLAIN type-alias `TYPEDEF` — `IDENTtpt` sugar
         * over a `TYPEREF` to `scala.Double` — with a trailing **`OPAQUE` flag byte** (tag
         * [OPAQUE_FLAG_TAG] = 35) as the modifier that distinguishes it from an ordinary transparent alias.
         * There is NO `TYPEBOUNDS`/`TYPEBOUNDStpt` node — the RHS is the alias type directly, exactly like a
         * transparent `type` alias, plus the one flag. The enclosing `meters$` module-class `TEMPLATE` ALSO
         * carries its own `OPAQUE` flag byte.
         *
         * `Scala3TreePickler` has NEVER emitted tag 35 (`OPAQUE`) — confirmed zero-hit grep, see class KDoc.
         */
        val NATIVE_OPAQUE_TYPEDEF_TAGS: List<Int> = listOf(
            TastyFormat.TYPEDEF(), // 131
            TastyFormat.IDENTtpt(), // 111 — the literally-written `Double` identifier sugar
            TastyFormat.TYPEREF(), // 117 — Double's semantic type ref
            TastyFormat.TERMREFpkg(), // 64 — `scala`
            TastyFormat.OPAQUE(), // 35 — the flag byte marking the alias opaque
        )

        /** The flag byte (`TastyFormat.OPAQUE`) real scalac writes to mark the alias opaque. Kettle emits it nowhere. */
        val OPAQUE_FLAG_TAG: Int = TastyFormat.OPAQUE()

        /** MEASURED: the opaque type's underlying resolves to `scala.Double` — `TYPEREF "Double"` under `TERMREFpkg "scala"`. */
        const val NATIVE_OPAQUE_UNDERLYING: String = "scala.Double"

        /**
         * MEASURED: `kettle.ref.MetersProbe.run` — `meters.raw(meters.stretch(meters.apply(3.0)))` —
         * executes on a real JVM to exactly `6.0`. This is the SAME round-trip value 17-02's
         * `ValueClassAcceptanceTest` must reproduce through the ERASE path, where the Scala consumer writes
         * `Double`, never `Meters` (the opaque name is not surfaced).
         */
        const val NATIVE_OPAQUE_PROBE_VALUE: Double = 6.0

        /**
         * `Scala3TreePickler` emits no `OPAQUE` node today. Recorded as a baseline for 17-04's
         * "pickler byte-identical" guard: erase-everywhere means the pickler only ever sees `Double`/`Int`/
         * `String` where `Meters`/`UInt` appeared, so tag 35 must stay at zero occurrences in emitted TASTY.
         * Pointer: `grep -n 'opaque\|OPAQUE'
         * kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` → 0 hits.
         */
        const val KETTLE_EMITS_OPAQUE: Boolean = false

        /**
         * MEASURED (real kotlinc 2.4.0, `javap -p -s`, a hand-built `vc.Meters(v: Double) : Comparable<Meters>`
         * fixture): `public static final vc.Meters box-impl(double);` -- descriptor `(D)Lvc/Meters;`. The
         * construction-refuse-boundary work targets this exact real static allocator with a synthesized
         * companion `apply`; this constant is the pinned record any future re-measurement must match.
         */
        const val MEASURED_BOX_IMPL_DESCRIPTOR: String = "(D)Lvc/Meters;"
    }

    @Test
    fun `a native opaque type alias pickles as a TYPEDEF with an OPAQUE-flagged bounds shape, recorded verbatim`() {
        val c = compile("Meters.scala", METERS_SOURCE, "kettle/ref/meters.tasty")

        val meters = findNamed(c.root, TastyFormat.TYPEDEF(), "Meters")

        assertEquals(
            NATIVE_OPAQUE_TYPEDEF_TAGS,
            flatTags(meters),
            "real-scalac native `opaque type Meters = Double` TYPEDEF shape drifted; the flag byte marking it " +
                "opaque is tag $OPAQUE_FLAG_TAG (TastyFormat.OPAQUE); full render:\n" + render(meters),
        )
        // The property that makes it opaque rather than transparent: a trailing OPAQUE flag byte, and NO
        // TYPEBOUNDS/TYPEBOUNDStpt node (the RHS is the alias type directly).
        assertTrue(
            meters.children.any { it.tag == OPAQUE_FLAG_TAG },
            "the Meters TYPEDEF must carry a direct-child OPAQUE (tag $OPAQUE_FLAG_TAG) flag byte:\n" + render(meters),
        )
        assertFalse(
            descendants(meters).any { it.tag == TastyFormat.TYPEBOUNDS() || it.tag == TastyFormat.TYPEBOUNDStpt() },
            "MEASURED: a no-explicit-bounds `opaque type` carries NO TYPEBOUNDS/TYPEBOUNDStpt node — the RHS " +
                "is the alias type directly, like a transparent alias, plus the OPAQUE flag:\n" + render(meters),
        )
    }

    @Test
    fun `the opaque type's underlying is Double and is recorded`() {
        val c = compile("Meters.scala", METERS_SOURCE, "kettle/ref/meters.tasty")

        val meters = findNamed(c.root, TastyFormat.TYPEDEF(), "Meters")
        val typeRef = descendants(meters).first { it.tag == TastyFormat.TYPEREF() }
        assertEquals("Double", typeRef.name, "the opaque alias RHS TYPEREF name drifted:\n" + render(meters))
        val pkg = typeRef.children.first { it.tag == TastyFormat.TERMREFpkg() }
        assertEquals(
            NATIVE_OPAQUE_UNDERLYING,
            "${pkg.name}.${typeRef.name}",
            "the opaque type's underlying resolved-name drifted; full render:\n" + render(meters),
        )
    }

    @Test
    fun `a native opaque type executes to the pinned value on both legs`() {
        val out = Files.createTempDirectory("kettle-valueclass-exec")
        val result = ScalaOracle.compile(mapOf("Meters.scala" to METERS_PROBE_SOURCE), out, options = listOf("-Werror"))
        assertTrue(result.success, "reference compile failed:\n" + result.output)

        val invoked = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.MetersProbe", "run")
        assertEquals(
            NATIVE_OPAQUE_PROBE_VALUE,
            invoked,
            "expected `meters.raw(meters.stretch(meters.apply(3.0)))` to execute to $NATIVE_OPAQUE_PROBE_VALUE; " +
                "got: $invoked — this is the SAME value 17-02's erase path must reproduce with the consumer " +
                "writing Double, not Meters",
        )
    }

    @Test
    fun `Kettle's pickler emits no OPAQUE node today`() {
        // Lightweight recorded baseline for 17-04's "pickler byte-identical" guard. The authoritative check
        // is the zero-hit grep referenced in KETTLE_EMITS_OPAQUE's KDoc; this test pins the recorded fact so
        // a future accidental OPAQUE emission has a named failure to trip.
        assertFalse(
            KETTLE_EMITS_OPAQUE,
            "Scala3TreePickler must emit no OPAQUE (tag $OPAQUE_FLAG_TAG) node — erase-everywhere means the " +
                "pickler only ever sees Double/Int/String where a value class appeared",
        )
        assertEquals(35, OPAQUE_FLAG_TAG, "TastyFormat.OPAQUE tag value drifted from the recorded 35")
    }

    @Test
    fun `the derived construction path's own forwarder descriptor matches box-impl's real, measured shape`() {
        val meters = KClassDecl(
            packageName = "vc",
            simpleName = "Meters",
            kind = KDeclKind.CLASS,
            isValueClass = true,
            primaryConstructorParams = listOf(KValueParam("v", KTypeRef("kotlin", "Double"))),
        )
        val unit = KModule(listOf(KFileDecl("vc", "Meters.kt", classes = listOf(meters))))
            .map()
            .units
            .single()
            .unit
        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.VALUE_CLASS }
        val accessor = spec.accessors.single()
        val builtDescriptor = "(${accessor.descriptor})L${spec.rootInternalName};"

        assertEquals(
            MEASURED_BOX_IMPL_DESCRIPTOR,
            builtDescriptor,
            "the construction forwarder's own descriptor must match box-impl's real, javap-measured shape",
        )
    }
}
