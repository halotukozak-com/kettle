package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * The Scala 3 extension-method TASTY shapes Kettle's EXT-01/EXT-02 pickler (06-03) must reproduce, plus a
 * ground-truth proof that SIP-54 multi-source extension resolution is genuinely LIVE (not just compiled) on
 * both matrix legs, and that a real name+receiver collision is still correctly diagnosed.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo -- never from recollection or from
 * `06-RESEARCH.md`'s own dump, which is the EXPECTED (not authoritative) outcome. Mirrors
 * `SealedGroundTruthTest`'s/`EnumGroundTruthTest`'s structure (04-01/04-06, 05-01): if one of these fails
 * after a Scala 3 bump, the PICKLER -- not this test -- is what changes.
 *
 * ### Measured `double`'s DEFDEF (zero own parameters, explicit parens -- the byte-correct Kotlin shape)
 *
 * ```
 * DEFDEF(130) name="double"
 *   PARAM(134) name="b"
 *     TYPEREF(117) name="Box"
 *       ...
 *   EMPTYCLAUSE(45)
 *   TYPEREF(117) name="Int" (return type)
 *   ... (rhs)
 *   EXTENSION(36)
 * ```
 * i.e. `PARAM, EMPTYCLAUSE`, then the return-type tree, then the body, with `EXTENSION` as the LAST child --
 * confirming the modifier is appended in the exact same "trailing flags after content" slot `pickleClass()`
 * already uses for `CASE`/`ENUM`/`SEALED`/`TRAIT`/`ABSTRACT`.
 *
 * ### Measured `plus`'s DEFDEF (one own parameter -- SPLITCLAUSE separates it from the receiver clause)
 *
 * ```
 * DEFDEF(130) name="plus"
 *   PARAM(134) name="b"
 *     TYPEREF(117) name="Box"
 *   SPLITCLAUSE(46)
 *   PARAM(134) name="n"
 *     TYPEREF(117) name="Int"
 *   TYPEREF(117) name="Int" (return type)
 *   ... (rhs)
 *   EXTENSION(36)
 * ```
 *
 * ### Measured `triple`'s DEFDEF (Scala's parens-free zero-arity shorthand -- NOT the Kotlin shape)
 *
 * ```
 * DEFDEF(130) name="triple"
 *   PARAM(134) name="b"
 *     TYPEREF(117) name="Box"
 *   TYPEREF(117) name="Int" (return type)
 *   ... (rhs)
 *   EXTENSION(36)
 * ```
 * i.e. a bare `PARAM` with NO trailing `EMPTYCLAUSE` at all -- confirming Pitfall 1's warning that this shape
 * must never be conflated with `double`'s `[PARAM, EMPTYCLAUSE]` shape, even though both are "zero own
 * parameters" at the source level.
 */
class ExtensionGroundTruthTest {
    /** Compiles [source] and decodes EVERY .tasty scalac wrote under the output directory. */
    private fun compileAll(
        fileName: String,
        source: String,
    ): List<AstNode> {
        val out = Files.createTempDirectory("kettle-extension-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        return Files
            .walk(out)
            .use { paths ->
                paths.filter { it.toString().endsWith(".tasty") }.toList()
            }.flatMap { tasty ->
                val layout = TastyDump.parse(Files.readAllBytes(tasty))
                AstDecoder.decode(layout.section("ASTs")!!.bytes, layout.names)
            }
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

    /** The parameter-clause marker tags of a DEFDEF, in written order: PARAM, EMPTYCLAUSE and SPLITCLAUSE only. */
    private fun AstNode.clauseTags(): List<Int> =
        children
            .map { it.tag }
            .filter {
                it == TastyFormat.PARAM() || it == TastyFormat.EMPTYCLAUSE() || it == TastyFormat.SPLITCLAUSE()
            }

    /** All non-null `.name` values reachable from [node], including through nested children. */
    private fun collectNames(node: AstNode): List<String> {
        val into = mutableListOf<String>()

        fun visit(n: AstNode) {
            n.name?.let { into += it }
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    companion object {
        private val EXT_SOURCE =
            "package kettle.extref\n\n" +
                "class Box(val value: Int)\n\n" +
                "extension (b: Box)\n" +
                "  def double(): Int = b.value * 2\n" +
                "  def plus(n: Int): Int = b.value + n\n" +
                "  def triple: Int = b.value * 3\n"

        private val MEMBER_SOURCE =
            "package kettle.extref\n\n" +
                "class Bar(val z: String)\n\n" +
                "class Holder(val prefix: String):\n" +
                "  extension (b: Bar)\n" +
                "    def show(): String = prefix + b.z\n"

        /** TASTY's `Modifier` byte for an extension method. Measured tag value: 36. */
        val EXTENSION_MODIFIER_TAG: Int = TastyFormat.EXTENSION()

        /** The literal measured byte, hardcoded so a silent TastyFormat drift is caught rather than absorbed. */
        const val MEASURED_EXTENSION_MODIFIER_BYTE: Int = 36

        /**
         * `extension (b: Box) def double(): Int` — the byte-correct shape for a Kotlin `fun Box.double(): Int`,
         * because Kotlin functions are ALWAYS fully parenthesized (06-RESEARCH.md Pitfall 1).
         */
        val EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.PARAM(), TastyFormat.EMPTYCLAUSE())

        /** `extension (b: Box) def plus(n: Int): Int` — SPLITCLAUSE separates receiver from a NON-EMPTY own clause. */
        val EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.PARAM(), TastyFormat.SPLITCLAUSE(), TastyFormat.PARAM())

        /**
         * `extension (b: Box) def triple: Int` — Scala's parens-FREE zero-arity shorthand. Valid TASTY, but the
         * WRONG translation of a Kotlin extension function. Pinned so the two can never be conflated.
         */
        val PARENS_FREE_EXTENSION_CLAUSE_TAGS: List<Int> = listOf(TastyFormat.PARAM())

        private val MULTI_SOURCE =
            "package kettle.extref\n\n" +
                "class A(val x: Int)\n" +
                "class B(val y: Int)\n\n" +
                "object AExt:\n" +
                "  extension (a: A) def show: String = a.x.toString\n\n" +
                "object BExt:\n" +
                "  extension (b: B) def show: String = b.y.toString\n\n" +
                "object Usage:\n" +
                "  import AExt.*\n" +
                "  import BExt.*\n" +
                "  def run(): String = (new A(1)).show + (new B(2)).show\n"

        private val COLLIDING_SOURCE =
            "package kettle.extref2\n\n" +
                "class A(val x: Int)\n\n" +
                "object Ext1:\n" +
                "  extension (a: A) def show: String = a.x.toString\n\n" +
                "object Ext2:\n" +
                "  extension (a: A) def show: String = \"!\" + a.x.toString\n\n" +
                "object Usage2:\n" +
                "  import Ext1.*\n" +
                "  import Ext2.*\n" +
                "  def run(): String = (new A(1)).show\n"

        /**
         * Real dotty commit `9464bf0086` ("Make SIP 54 (Multi-Source Extension Overloads) a standard
         * feature (#17441)", 2023-10-03) first shipped in the 3.4.0 release line and was NEVER
         * backported to the 3.3.x LTS maintenance branch -- confirmed directly against a full local
         * dotty git history checkout: `git merge-base --is-ancestor 9464bf0086 3.3.8` fails,
         * `git merge-base --is-ancestor 9464bf0086 3.8.4` succeeds. Measured 2026-08-26.
         */
        val MEASURED_SIP54_MINIMUM_SCALA_MINOR: Pair<Int, Int> = 3 to 4

        /** True when [ScalaOracle.scalaVersion] is at or above [MEASURED_SIP54_MINIMUM_SCALA_MINOR]. */
        private fun currentScalaHasSip54(): Boolean {
            val parts = ScalaOracle.scalaVersion.split(".").mapNotNull { it.toIntOrNull() }
            val major = parts.getOrElse(0) { 0 }
            val minor = parts.getOrElse(1) { 0 }
            val (floorMajor, floorMinor) = MEASURED_SIP54_MINIMUM_SCALA_MINOR
            return major > floorMajor || (major == floorMajor && minor >= floorMinor)
        }
    }

    @Test
    fun `TastyFormat EXTENSION is the measured modifier byte 36`() {
        assertEquals(MEASURED_EXTENSION_MODIFIER_BYTE, EXTENSION_MODIFIER_TAG)
    }

    @Test
    fun `a zero-own-parameter extension with explicit parens pickles PARAM then EMPTYCLAUSE`() {
        val roots = compileAll("Ext.scala", EXT_SOURCE)
        val double = defDefNamed(roots, "double")
        assertEquals(
            EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS,
            double.clauseTags(),
            "zero-own-parameter extension clause shape drifted; measured tags: " + double.clauseTags(),
        )
        val receiverParam = double.children.first { it.tag == TastyFormat.PARAM() }
        assertEquals("b", receiverParam.name)
        assertTrue(collectNames(receiverParam).contains("Box"), "receiver PARAM must reference Box")
    }

    @Test
    fun `the EXTENSION modifier is the LAST child of the DEFDEF, after the return type`() {
        val roots = compileAll("Ext.scala", EXT_SOURCE)
        val double = defDefNamed(roots, "double")
        assertEquals(EXTENSION_MODIFIER_TAG, double.children.last().tag)
        val secondToLast = double.children[double.children.size - 2]
        assertTrue(
            secondToLast.tag != TastyFormat.PARAM() &&
                secondToLast.tag != TastyFormat.EMPTYCLAUSE() &&
                secondToLast.tag != TastyFormat.SPLITCLAUSE(),
            "expected the return-type tree between the last clause marker and EXTENSION, found tag ${secondToLast.tag}",
        )
    }

    @Test
    fun `an extension with its own non-empty clause pickles PARAM SPLITCLAUSE PARAM`() {
        val roots = compileAll("Ext.scala", EXT_SOURCE)
        val plus = defDefNamed(roots, "plus")
        assertEquals(EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS, plus.clauseTags())
        val params = plus.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals("b", params[0].name)
        assertEquals("n", params[1].name)
        assertEquals(EXTENSION_MODIFIER_TAG, plus.children.last().tag)
    }

    @Test
    fun `the parens-free Scala shorthand pickles a bare PARAM with no EMPTYCLAUSE and is NOT the Kotlin shape`() {
        val roots = compileAll("Ext.scala", EXT_SOURCE)
        val triple = defDefNamed(roots, "triple")
        assertEquals(PARENS_FREE_EXTENSION_CLAUSE_TAGS, triple.clauseTags())
        assertNotEquals(PARENS_FREE_EXTENSION_CLAUSE_TAGS, EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS)
    }

    @Test
    fun `each def under one extension clause pickles as an independent DEFDEF with its own receiver copy`() {
        val roots = compileAll("Ext.scala", EXT_SOURCE)
        val double = defDefNamed(roots, "double")
        val plus = defDefNamed(roots, "plus")
        val triple = defDefNamed(roots, "triple")

        val defDefs = listOf(double, plus, triple)
        assertEquals(3, defDefs.map { System.identityHashCode(it) }.toSet().size)

        for (d in defDefs) {
            val receiverParams = d.children.filter { it.tag == TastyFormat.PARAM() && it.name == "b" }
            assertEquals(1, receiverParams.size, "expected exactly one 'b' PARAM on ${d.name}")
            assertEquals(EXTENSION_MODIFIER_TAG, d.children.last().tag)
        }

        fun isDescendantOfAny(node: AstNode, others: List<AstNode>): Boolean {
            fun contains(root: AstNode, target: AstNode): Boolean {
                if (root === target) return false
                return root.children.any { it === target || contains(it, target) }
            }
            return others.filter { it !== node }.any { contains(it, node) }
        }
        for (d in defDefs) {
            assertFalse(isDescendantOfAny(d, defDefs), "${d.name} must not be a descendant of another DEFDEF")
        }
    }

    @Test
    fun `a member extension function declared in a class body has the identical shape and no marker for the enclosing class`() {
        val roots = compileAll("Member.scala", MEMBER_SOURCE)
        val holderTypeDef =
            roots
                .asSequence()
                .flatMap { sequenceOf(it) + it.children.asSequence() }
                .firstOrNull { it.tag == TastyFormat.TYPEDEF() && it.name == "Holder" }
                ?: error("no TYPEDEF named Holder found")
        val template = holderTypeDef.child(TastyFormat.TEMPLATE()) ?: error("Holder TYPEDEF has no TEMPLATE child")
        val show = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "show" }

        assertEquals(EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS, show.clauseTags())
        val receiverParams = show.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals(1, receiverParams.size)
        assertEquals("b", receiverParams.single().name)
        assertTrue(collectNames(receiverParams.single()).contains("Bar"))
        assertEquals(EXTENSION_MODIFIER_TAG, show.children.last().tag)
    }

    // ---- EXT-02 ground truth

    /**
     * **06-RESEARCH.md Pattern 3 / Pitfall 5 CORRECTION, measured 2026-08-26 -- MEASUREMENT WINS.**
     *
     * 06-RESEARCH.md claimed (HIGH confidence, but factually WRONG) that this exact multi-source
     * extension scenario compiled and executed correctly on BOTH `scala3-compiler_3` 3.3.8 and 3.8.4.
     * Re-running it here for real against the actually-pinned 3.3.8 jar shows it does **NOT**: 3.3.8
     * rejects `(new A(1)).show` with a plain import-ambiguity error --
     * `Reference to show is ambiguous. It is both imported by import kettle.extref.AExt._ and imported
     * subsequently by import kettle.extref.BExt._` -- never even reaching per-receiver-type extension
     * resolution. 3.8.4 succeeds and returns `"12"`, exactly as 06-RESEARCH.md described.
     *
     * The root cause (confirmed against a full local dotty git history checkout, not assumed): SIP-54
     * ("Multi-Source Extension Overloads") landed as commit `9464bf0086` ("Make SIP 54 ... a standard
     * feature (#17441)", 2023-10-03) and shipped starting in the **3.4.0** release line. It was never
     * backported to the 3.3.x LTS maintenance branch: `git merge-base --is-ancestor 9464bf0086 3.3.8`
     * fails; the same check against `3.8.4` succeeds. This is not a "still evolving, re-check later"
     * situation (06-RESEARCH.md Pitfall 5's framing) -- it is a firm, permanent structural fact about
     * the 3.3.x LTS branch: the feature is architecturally absent, not merely flaky.
     *
     * **Consequence for EXT-02 (flagged here for the plan/roadmap owner, not silently decided by this
     * measurement-only plan):** EXT-02 ("multiple generated extension methods sharing a name can be
     * imported together in one Scala 3 file without spurious ambiguity errors") as literally worded
     * CANNOT be satisfied by Kettle-emitted output on the project's documented 3.3.8 LTS floor via
     * ordinary wildcard-import multi-source resolution -- this is a target-COMPILER capability gap on
     * the consumer side, not something Kettle's emitter controls or can work around (PITFALLS.md
     * Pitfall 7's own documented recovery: "bump the documented minimum Scala 3 version"). The two
     * tests below freeze BOTH the pre-SIP-54 (3.3.x) and post-SIP-54 (>=3.4.0) behavior as permanent,
     * version-conditional ground truth, per [currentScalaHasSip54]/[MEASURED_SIP54_MINIMUM_SCALA_MINOR]
     * -- this is intentionally NOT the same shape as 06-RESEARCH.md's original assumption of one
     * uniform expected outcome across both matrix legs.
     */
    @Test
    fun `two same-named extension methods on DIFFERENT receiver types resolve per the measured per-version SIP-54 capability`() {
        val out = Files.createTempDirectory("kettle-extension-multi")
        val result =
            ScalaOracle.compile(
                mapOf("Multi.scala" to MULTI_SOURCE),
                out,
                options = listOf("-Werror"),
            )
        if (currentScalaHasSip54()) {
            assertTrue(result.success, "multi-source extension resolution failed to compile:\n" + result.output)
            val value =
                ScalaOracle.invokeObjectMethod(
                    listOf(out),
                    "kettle.extref.Usage",
                    "run",
                )
            assertEquals("12", value)
        } else {
            assertFalse(
                result.success,
                "expected pre-SIP-54 Scala ${ScalaOracle.scalaVersion} to still reject multi-source " +
                    "extension resolution (the feature is architecturally absent below 3.4.0), but it compiled:\n" +
                    result.output,
            )
            assertTrue(
                result.output.contains("Reference to show is ambiguous"),
                "expected dotc's pre-SIP-54 plain import-ambiguity diagnostic, got:\n" + result.output,
            )
        }
    }

    @Test
    fun `two same-named extension methods on the SAME receiver type are still genuinely diagnosed, with a per-version-measured message`() {
        val out = Files.createTempDirectory("kettle-extension-collide")
        val result = ScalaOracle.compile(mapOf("Collide.scala" to COLLIDING_SOURCE), out)
        assertFalse(result.success, "expected a genuine same-name/same-receiver collision to be rejected")
        if (currentScalaHasSip54()) {
            assertTrue(
                result.output.contains("Ambiguous extension methods"),
                "expected dotc's post-SIP-54 'Ambiguous extension methods' diagnostic, got:\n" + result.output,
            )
        } else {
            assertTrue(
                result.output.contains("Reference to show is ambiguous"),
                "expected dotc's pre-SIP-54 plain import-ambiguity diagnostic (extension-specific resolution " +
                    "never runs below 3.4.0, so even a genuine collision is rejected earlier, with different " +
                    "wording), got:\n" + result.output,
            )
        }
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }
}
