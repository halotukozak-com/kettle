package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * BOUNDS-02 (`.planning/FEATURE-PARITY.md` row 27's f-bound half), Phase 16, 16-03.
 *
 * **BOUNDS-02 class-level self-reference: REFUSED (v2).** `16-PROTOTYPE-FINDINGS.md` ("Open Question 1
 * resolved") found that `classLevelTypeParam`'s bound-writing path writes the tree-position `APPLIEDtpt`
 * (162) tag for ANY class-level APPLIED upper bound (self-referential or not, e.g. `Comparable<T>`), where
 * real scalac's class-level `TYPEBOUNDS` hi-slot expects the semantic `APPLIEDtype` (161) tag --
 * `scala.MatchError: 162` at real-consumer unpickle time. The user chose refuse-with-diagnostic +
 * defer-to-v2 (2026-09-03) over fixing the tag now, mirroring `BOUNDS-01`'s own erasure-divergence descope
 * (Phase 15). `KotlinToScala3Mapper.mapTypeParam`'s new `ownerIsClass` guard (this plan) refuses the whole
 * class-level type-parameter clause the moment ANY of its upper bounds is an APPLIED type -- `Sorter` and
 * `Ranked` below -- while a sibling declaration with only PLAIN (non-applied) class-level bounds still
 * ships (Phase 15's own shape, `PlainMultiBound` below, mirroring `IntersectionBoundShapeAcceptanceTest`).
 *
 * **BOUNDS-02 method-level self-reference: SINGLE-bound SUPPORTED as of Phase 37 (FBOUND-01), MULTI-bound
 * still REFUSED (v2).** See the dedicated KDoc paragraph on the method-level `@Test` below for the measured
 * PRE-Phase-37 failure mode (Phase 15's own Problem B, `JvmErasure` erasure of a bounded method type-param
 * to `Object` in the module forwarder) and the Phase 37 fix.
 */
class FBoundAcceptanceTest {
    private companion object {
        //language=kotlin
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            class Sorter<T : Comparable<T>>(val value: T) {
                fun pick(other: T): Int = value.compareTo(other)
            }

            class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
                fun beats(other: T): Boolean = value.compareTo(other) > 0
            }

            class Plain(val n: Int)

            interface Named
            interface Aged

            class PlainMultiBound<T>(val value: T) where T : Named, T : Aged

            object MaxOf {
                fun <T : Comparable<T>> maxOf(a: T, b: T): T = if (a >= b) a else b
            }
            """

        /** Same idiom as `DefaultArgumentAcceptanceTest`: a real consumer needs `kotlin-stdlib` transitively. */
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "FBound.kt" to FIXTURE_SOURCE.trimIndent())

    @Test
    fun `a class-level applied f-bound is refused with a located diagnostic, not emitted broken`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertTrue(
            out.kettleWarnings.any { it.contains("Sorter") && it.contains("[at FBound.kt:") },
            "expected a located diagnostic naming Sorter + a source line; got:\n$warningsText",
        )

        // The module still compiled -- KettleEmittedClasspath.from itself asserts attribution.total > 0 --
        // and the sibling, non-type-parameterized declaration still emitted real TASTY.
        assertTrue(
            out.files.contains("kettle/sample/Plain.tasty"),
            "the sibling Plain declaration must still emit TASTY despite Sorter's refusal; files were: ${out.files}",
        )
        assertFalse(
            out.kettleWarnings.any { it.contains("Plain.") || it.contains(".Plain:") },
            "the unrelated sibling Plain must not itself be refused; got:\n$warningsText",
        )
    }

    @Test
    fun `an applied f-bound component inside a class-level multi-bound is also refused (Comparable of T triggers the same guard)`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertTrue(
            out.kettleWarnings.any { it.contains("Ranked") && it.contains("[at FBound.kt:") },
            "expected Ranked's where T : Comparable<T>, T : Serializable clause to be refused too -- " +
                "Comparable<T> is applied, so the same class-level guard must catch it (do not partially " +
                "emit); got:\n$warningsText",
        )
    }

    @Test
    fun `a class-level multi-bound of PLAIN (non-applied) traits is unaffected (Phase 15 shape)`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertFalse(
            out.kettleWarnings.any { it.contains("PlainMultiBound") },
            "a class-level bound consisting ONLY of plain (non-applied) traits (Phase 15's shipped shape) " +
                "must NOT be refused by the new applied-bound guard; got:\n$warningsText",
        )
        assertTrue(
            out.files.contains("kettle/sample/PlainMultiBound.tasty"),
            "PlainMultiBound must still emit real TASTY; files were: ${out.files}",
        )

        // Phase 15's own plain-trait class-level multi-bound regression pins
        // (IntersectionBoundGroundTruthTest.kt / IntersectionBoundShapeAcceptanceTest.kt) operate at a
        // DIFFERENT layer -- hand-built Scala3 IR straight into the emitter, bypassing this mapper-level
        // guard entirely -- so this JVM-process test cannot observe their working-tree state directly; the
        // `git status --porcelain` byte-unmoved confirmation for those two files is the plan's own
        // <verify>/<verification> shell-level check (more reliable than shelling out to git from inside a
        // JUnit test), and this SUMMARY records the result.
    }

    // ---- Task 2: the method-level f-bound fork -------------------------------------------------------

    /**
     * **BOUNDS-02 method-level self-reference: the SINGLE-bound case is SUPPORTED as of Phase 37
     * (FBOUND-01).** The PRE-Phase-37 failure mode (16-03 Task 2, measured before any guard existed):
     * `fun <T : Comparable<T>> maxOf(a: T, b: T): T` hit Phase 15's own Problem B (`15-02-SUMMARY.md`) --
     * `RuntimeBackingSpec` built the `MaxOf$` facade forwarder for the `JvmErasure`-erased descriptor
     * `maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;`, but kotlinc's real compiled method is
     * the BOUND-erased `maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` -- an
     * exact descriptor mismatch, so `runtimeBacking.skipped` listed `MaxOf.maxOf`:
     * `"kettle/sample/MaxOf$.maxOf expected kettle/sample/MaxOf.maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;, but that host declares under 'maxOf': [maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;]"`.
     * A real Scala consumer's `maxOf[Int](3, 7)` also failed to TYPECHECK against the emitted bound
     * (`Int` does not conform to `kotlin.Comparable[Int]`), independently confirming the same underlying
     * gap. Kettle's mapper refused the whole declaration with a located `FBOUNDED_METHOD_TYPE_PARAMETER`
     * diagnostic rather than expose the runtime trap.
     *
     * **The Phase 37 fix.** Plan 37-05 threaded a `typeParamBounds: Map<String, Scala3TypeRef>` parameter
     * into the bound-aware `JvmDescriptors`/`JvmErasure` `descriptorOf` duplicate pair, supplied at
     * `RuntimeBackingSpec`'s method-forwarder call site via `def.typeParams.associate { it.name to
     * it.upperBound }` -- a bounded method type parameter now erases to its bound's own raw erasure,
     * matching kotlinc's real descriptor. Plan 37-06 narrowed `KotlinToScala3Mapper.mapTypeParam`'s
     * `FBOUNDED_METHOD_TYPE_PARAMETER` guard to `remainingBounds.size > 1`, so this exact single-bound shape
     * is no longer refused. Arrow's sibling-bound `Atomic.update <V, U: V, R>` remains unaffected (`U`'s
     * bound is `V`, not `U`) -- confirmed green by
     * `ArrowExtensionFunctionAcceptanceTest`/`ArrowModuleCompileSmokeTest`. The MULTI-bound case (`where
     * T : Comparable<T>, T : Serializable`) remains refused -- Kotlin's first-bound erasure vs Scala's
     * lexicographic `TypeErasure.erasedGlb` tie-break is a real, still-unfixed divergence
     * (`15-02-SUMMARY.md` "Problem A", v2) -- see `FBoundedMethodTypeParamNarrowingTest` in `kettle-mapper`.
     *
     * **Why the consumer calls `maxOf[java.lang.Integer]`, not `maxOf[Int]` (measured this session, real
     * dotc).** This is a genuine, unrelated Scala 3 type-system fact, not a Kettle gap: `scala.Int` (an
     * `AnyVal`) is never itself a subtype of `java.lang.Comparable[Int]` -- only its BOXED form
     * `java.lang.Integer` implements `Comparable[Integer]`. `maxOf[Int](3, 7)` fails
     * `-- Type argument Int does not conform to upper bound Comparable[Int]` against a REAL, unmodified
     * `T <: java.lang.Comparable[T]` bound (confirmed with a standalone `dotty.tools.dotc` probe against a
     * hand-written `def maxOf[T <: java.lang.Comparable[T]]`, no Kettle involved at all); even Scala's own
     * classic `java.util.Collections.max(List(1,2,3).asJava)` idiom fails identically for the same reason.
     * `maxOf[java.lang.Integer](3, 7)` is the correct, idiomatic way to call ANY `Comparable`-bounded
     * Java/Kotlin generic method from Scala with integer literals -- auto-boxing applies at the call site,
     * and the declared `Int` return type auto-unboxes the result, so the proof is unweakened.
     */
    @Test
    fun `a single-bound f-bounded method type parameter compiles and executes from real Scala 3 (FBOUND-01)`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        // (a) no MaxOf-naming diagnostic at all -- the declaration is no longer refused.
        assertEquals(
            0,
            out.kettleWarnings.count { it.contains("MaxOf") },
            "expected zero Kettle warnings naming MaxOf (FBOUND-01: the single-bound case is supported); got:\n$warningsText",
        )

        // (b) anti-vacuity: the declaration really emitted real TASTY.
        assertTrue(
            out.files.contains("kettle/sample/MaxOf.tasty"),
            "MaxOf must emit real TASTY; files were: ${out.files}",
        )

        // (c) no runtime-backing skip naming MaxOf.maxOf -- the module-facade forwarder's descriptor now
        // matches kotlinc's real, bound-erased method. The measured PRE-fix skip string is quoted here so a
        // regression is instantly recognizable.
        val skipped = out.attribution.runtimeBacking.skipped
        assertTrue(
            skipped.none { it.contains("MaxOf.maxOf") },
            "expected no runtime-backing skip naming MaxOf.maxOf (the PRE-Phase-37 failure mode was: " +
                "\"kettle/sample/MaxOf\$.maxOf expected kettle/sample/MaxOf.maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;, " +
                "but that host declares under 'maxOf': [maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;]\"); " +
                "got: $skipped",
        )

        // (d) a real Scala 3 consumer COMPILES against the emitted MaxOf.
        val consumerOut = Files.createDirectories(tmp.resolve("maxof-consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Run3.scala" to
                        """
                        package kettle.consumer
                        object Run3:
                          def run: Int = kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7)
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            )
        assertTrue(
            compiled.success,
            "expected kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7) to compile against the FBOUND-01-fixed forwarder:\n" +
                compiled.output,
        )

        // (e) the compiled consumer EXECUTES on a real JVM and returns the concrete value 7, not merely a
        // zero exit code / successful compile.
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.Run3",
                "run",
            )
        assertEquals(7, result, "expected kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7) to return 7; got: $result")
    }
}
