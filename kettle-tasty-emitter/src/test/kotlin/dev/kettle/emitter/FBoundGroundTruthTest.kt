package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.nio.file.Files
import java.nio.file.Path

/**
 * **MEASUREMENT ONLY — this file carries NO requirement ID (BOUNDS-02 is ticked only by 16-04).**
 *
 * Changes no production code. Two jobs:
 *
 *  1. **Pins the CURRENT Kettle-emit failure mode for a class-level f-bound** (`class Sorter<T : Comparable<T>>`).
 *     Emitting it through today's `Scala3TreePickler` throws an uncaught `IllegalArgumentException` from
 *     `typeRef`'s `requireNotNull(owner)` — CURRENT source line
 *     `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:987`
 *     (`requireNotNull(owner) { "type-parameter reference '${'$'}{ref.simpleName}' has no enclosing class to qualify it" }`,
 *     re-read at 16-01 execution time, commit `06f1c77`). Call path (16-RESEARCH §3):
 *     `pickleClass(Sorter)` -> `primaryConstructor(Sorter)` -> `constructorLevelTypeParam(T : Comparable[T])`
 *     -> `upperBoundTree(param, owner = null)` -> `typeRef(Comparable[T], null)` -> `appliedType`
 *     -> `typeRef(T, owner = null)` -> `requireNotNull(null)` throws.
 *     This is an UNCAUGHT crash of the whole emit, NOT a located `UnsupportedConstruct` refusal — so 16-02's
 *     fix target is precise. **`emitting a class-level f-bound throws ...` below is EXPECTED TO BE INVERTED
 *     by 16-02** (the emit will then succeed and resolve `T` to a `TYPEREFdirect` self-reference,
 *     16-RESEARCH §3); a red there after 16-02 is the feature landing, not a regression. 16-04's regression
 *     guard does NOT include this test's current form.
 *
 *  2. **Dumps real scalac's own native `class Sorter[T <: Comparable[T]]` class-level `TYPEPARAM` shape** as
 *     a COMPARISON REFERENCE, on BOTH matrix legs — resolving the native half of 16-RESEARCH Open Question 1.
 *     `NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS` freezes the preorder tag sequence; the named boolean
 *     `NATIVE_CLASS_FBOUND_INNER_T_IS_TYPEREFDIRECT` records whether the inner `T` inside the `Comparable[T]`
 *     bound is a `TYPEREFdirect` self-reference or an owner-qualified by-name projection. The native shape is
 *     also executed (`SorterProbe.run == 5`) — the value 16-03's `FBoundAcceptanceTest` class-level case must
 *     reproduce through the Kettle path.
 *
 * Run on BOTH matrix legs independently (`-PscalaTestVersion=3.8.4` then `-PscalaTestVersion=3.3.8`,
 * sequentially — the documented concurrent-Gradle-build corruption hazard, 08-05 / 08-10 / 13-03).
 *
 * The `Compiled` / `compile(fileName, source, tastyRelPath)` / `flatTags` / `descendants` / `render`
 * helpers are copied verbatim from `Row27GroundTruthTest` / `IntersectionBoundGroundTruthTest`; only the
 * temp-dir prefix is renamed to `kettle-fbound-shape`.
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

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun classLevelTypeParamT(
        c: Compiled,
        className: String,
    ): AstNode {
        val cls = descendants(c.root).first { it.tag == TastyFormat.TYPEDEF() && it.name == className }
        val template = cls.child(TastyFormat.TEMPLATE()) ?: error("no TEMPLATE on $className:\n" + render(cls))
        return template.childrenWith(TastyFormat.TYPEPARAM()).firstOrNull { it.name == "T" }
            ?: error("no class-level TYPEPARAM 'T' on $className:\n" + render(template))
    }

    // ---- Fixture 1: the hand-built model that trips the current throw ----------------------------

    /** `class kettle.ref.Sorter[T <: Comparable[T]](val value: T)` as a Kettle Scala3 model. */
    private fun sorterUnit(): Scala3SourceUnit =
        Scala3SourceUnit(
            packageName = "kettle.ref",
            rootName = "Sorter",
            classDef =
                Scala3ClassDef(
                    packageName = "kettle.ref",
                    simpleName = "Sorter",
                    classParent = Scala3TypeRef.OBJECT,
                    typeParams =
                        listOf(
                            Scala3TypeParam(
                                name = "T",
                                upperBound =
                                    Scala3TypeRef(
                                        packageName = "java.lang",
                                        simpleName = "Comparable",
                                        typeArguments = listOf(Scala3TypeRef.typeParam("T")),
                                    ),
                            ),
                        ),
                    ctorParams = listOf(Scala3Param("value", Scala3TypeRef.typeParam("T"))),
                    methods =
                        listOf(
                            Scala3DefDef(
                                "pick",
                                Scala3TypeRef.INT,
                                params = listOf(Scala3Param("other", Scala3TypeRef.typeParam("T"))),
                            ),
                        ),
                ),
        )

    @Test
    fun `emitting a class-level f-bound throws IllegalArgumentException from typeRef's requireNotNull(owner) today`() {
        val out = Files.createTempDirectory("kettle-fbound-emit")
        val thrown =
            assertThrows<IllegalArgumentException> {
                Scala3TastyEmitter().writeTo(sorterUnit(), out, createRootClassFile = true)
            }
        assertTrue(
            thrown.message?.contains("has no enclosing class to qualify it") == true,
            "expected the ownerless type-parameter-reference throw from typeRef's requireNotNull(owner) " +
                "(Scala3TreePickler.kt:987 at commit 06f1c77) — an UNCAUGHT crash of the whole emit, NOT a " +
                "located UnsupportedConstruct refusal. 16-02 makes this emit SUCCEED (T -> TYPEREFdirect " +
                "self-reference); a failure here after 16-02 is the feature landing.\nactual message: " +
                thrown.message,
        )
    }

    // ---- Fixture 2 + 3: real scalac's native class-level f-bound --------------------------------

    @Test
    fun `real scalac's native class Sorter of T bounded by Comparable of T pickles a class-level TYPEPARAM whose inner T is recorded`() {
        val c = compile("Sorter.scala", NATIVE_SORTER_SOURCE, "kettle/ref/Sorter.tasty")
        val typeParamT = classLevelTypeParamT(c, "Sorter")
        val tags = flatTags(typeParamT)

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
                ". This is the native-side input to 16-RESEARCH Open Question 1.\n" + render(typeParamT),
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
            "MEASURED: `new Sorter[Num](Num(9)).pick(Num(4))` == 9 - 4 == 5. This is the value 16-03's " +
                "FBoundAcceptanceTest class-level case must reproduce through the Kettle path; got: $value",
        )
    }

    private companion object {
        //language=Scala
        const val NATIVE_SORTER_SOURCE =
            "package kettle.ref\n\n" +
                "class Sorter[T <: Comparable[T]](val value: T):\n" +
                "  def pick(other: T): Int = value.compareTo(other)\n"

        //language=Scala
        const val EXEC_PROBE_SOURCE =
            "package kettle.ref\n\n" +
                "class Sorter[T <: Comparable[T]](val value: T):\n" +
                "  def pick(other: T): Int = value.compareTo(other)\n\n" +
                "final class Num(val n: Int) extends Comparable[Num]:\n" +
                "  def compareTo(o: Num): Int = n - o.n\n\n" +
                "object SorterProbe:\n" +
                "  def run: Int = new Sorter[Num](new Num(9)).pick(new Num(4))\n"

        /**
         * Real scalac's native class-level `TYPEPARAM T` preorder tag sequence for
         * `class Sorter[T <: Comparable[T]]`. Frozen from the measurement; byte-structurally identical on
         * both matrix legs (only interned-name-table indices differ, which flatTags does not observe).
         */
        val NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 163, 117, 64, 161, 117, 64, 116, 90, 116, 64, 6, 22)
        // MEASURED (both legs, 2026-09-03):
        //   TYPEPARAM(133) T
        //     TYPEBOUNDS(163)
        //       TYPEREF(117) Nothing -> TERMREFpkg(64) scala                       (lo)
        //       APPLIEDtype(161)                                                    (hi = Comparable[T])
        //         TYPEREF(117) Comparable -> TERMREFpkg(64) java.lang
        //         TYPEREFsymbol(116) -> THIS(90) -> TYPEREFsymbol(116) -> TERMREFpkg(64) kettle.ref   (the inner T)
        //     PRIVATE(6) LOCAL(22)

        /**
         * Whether the inner `T` inside the `Comparable[T]` class-level bound is a `TYPEREFdirect` (63)
         * self-reference (`true`) or an owner-qualified by-name projection (`false`). 16-RESEARCH Open
         * Question 1's native input.
         *
         * **MEASURED `false`:** native scalac writes the class-level f-bound's inner `T` as a `THIS`-chained
         * owner-qualified projection (`TYPEREFsymbol -> THIS -> TYPEREFsymbol -> TERMREFpkg kettle.ref`),
         * NOT a `TYPEREFdirect`. This is the SAME by-name `Sorter#T` form Kettle's `classLevelTypeParam`
         * already emits for every class-type-param reference — strong native evidence that Open Question 1's
         * answer is "class-level by-name suffices", i.e. `classLevelTypeParam` needs no self-aware change.
         */
        const val NATIVE_CLASS_FBOUND_INNER_T_IS_TYPEREFDIRECT: Boolean = false
    }
}
