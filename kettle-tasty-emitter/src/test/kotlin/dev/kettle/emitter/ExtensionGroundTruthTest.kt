package dev.kettle.emitter

import dev.kettle.emitter.ExtensionGroundTruthTest.Companion.currentScalaHasSip54
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
    companion object {
        /** TASTY's `Modifier` byte for an extension method. Measured tag value: 36. */
        val EXTENSION_MODIFIER_TAG: Int = TastyFormat.EXTENSION()

        /** The literal measured byte, hardcoded so a silent TastyFormat drift is caught rather than absorbed. */
        const val MEASURED_EXTENSION_MODIFIER_BYTE: Int = 36

        //language=Scala
        private val MULTI_SOURCE = """
            package kettle.extref

            class A(val x: Int)
            class B(val y: Int)

            object AExt:
              extension (a: A) def show: String = a.x.toString

            object BExt:
              extension (b: B) def show: String = b.y.toString

            object Usage:
              import AExt.*
              import BExt.*
              def run(): String = (new A(1)).show + (new B(2)).show
        """.trimIndent()

        //language=Scala
        private val COLLIDING_SOURCE = """
            package kettle.extref2

            class A(val x: Int)

            object Ext1:
              extension (a: A) def show: String = a.x.toString

            object Ext2:
              extension (a: A) def show: String = "!" + a.x.toString

            object Usage2:
              import Ext1.*
              import Ext2.*
              def run(): String = (new A(1)).show
        """.trimIndent()

        /**
         * Real dotty commit `9464bf0086` ("Make SIP 54 (Multi-Source Extension Overloads) a standard
         * feature (#17441)", 2023-10-03) first shipped in the 3.4.0 release line and was NEVER
         * backported to the 3.3.x LTS maintenance branch -- confirmed directly against a full local
         * dotty git history checkout: `git merge-base --is-ancestor 9464bf0086 3.3.8` fails,
         * `git merge-base --is-ancestor 9464bf0086 3.8.4` succeeds. Measured 2026-08-26.
         */
        val MEASURED_SIP54_MINIMUM_SCALA_MINOR: Pair<Int, Int> = 3 to 4

        /** `extension (b: Box) def double: Int` -- zero own parameters, explicit parens: `[PARAM, EMPTYCLAUSE]`.
         *  Used externally by `Scala3TreePicklerTest`. */
        val EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS: List<Int> = listOf(TastyFormat.PARAM(), TastyFormat.EMPTYCLAUSE())

        /** `extension (b: Box) def plus(n: Int): Int` -- SPLITCLAUSE separates receiver from a NON-EMPTY own
         *  clause. Used externally by `Scala3TreePicklerTest`. */
        val EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.PARAM(), TastyFormat.SPLITCLAUSE(), TastyFormat.PARAM())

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
        val result = ScalaOracle.compile(
            mapOf("Multi.scala" to MULTI_SOURCE),
            out,
            options = listOf("-Werror"),
        )
        if (currentScalaHasSip54()) {
            assertTrue(result.success, "multi-source extension resolution failed to compile:\n" + result.output)
            val value = ScalaOracle.invokeObjectMethod(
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
}
