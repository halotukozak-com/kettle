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
 * **BOUNDS-02 method-level self-reference: REFUSED (v2).** See the dedicated KDoc paragraph on the
 * method-level `@Test` below for the measured failure mode (Phase 15's own Problem B, `JvmErasure`
 * erasure of a bounded method type-param to `Object` in the module forwarder).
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
     * **BOUNDS-02 method-level self-reference: REFUSED (v2).** Measured (16-03 Task 2, no production
     * change first): `fun <T : Comparable<T>> maxOf(a: T, b: T): T` hits Phase 15's own Problem B
     * (`15-02-SUMMARY.md`) -- `RuntimeBackingSpec` builds the `MaxOf$` facade forwarder for the
     * `JvmErasure`-erased descriptor `maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;`, but
     * kotlinc's real compiled method is the BOUND-erased `maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`
     * -- an exact descriptor mismatch, so `runtimeBacking.skipped` lists `MaxOf.maxOf` (measured verbatim
     * before any guard existed: `"kettle/sample/MaxOf$.maxOf expected kettle/sample/MaxOf.maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;, but that host declares under 'maxOf': [maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;]"`).
     * A real Scala consumer's `maxOf[Int](3, 7)` also fails to TYPECHECK against the emitted bound
     * (`Int` does not conform to `kotlin.Comparable[Int]`), independently confirming the same underlying
     * gap. `JvmErasure` is NOT modified (v2 scope); instead `mapTypeParam`'s new `ownerIsMethod`
     * self-reference guard refuses the whole declaration with a located `FBOUNDED_METHOD_TYPE_PARAMETER`
     * diagnostic. Arrow's sibling-bound `Atomic.update <V, U: V, R>` is NOT self-referential (`U`'s bound
     * is `V`, not `U`) and is unaffected -- confirmed green by
     * `ArrowExtensionFunctionAcceptanceTest`/`ArrowModuleCompileSmokeTest`.
     */
    @Test
    fun `a method-level f-bounded type parameter is refused with a located diagnostic (BOUNDS-02 method-level deferred to v2)`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        val maxOfWarnings = out.kettleWarnings.filter { it.contains("MaxOf") }
        assertEquals(1, maxOfWarnings.size, "expected exactly one located diagnostic naming MaxOf.maxOf; got:\n$warningsText")
        val warning = maxOfWarnings.single()
        assertTrue(warning.contains("kettle.sample.MaxOf.maxOf") || warning.contains(".T"), "warning was: $warning")
        assertTrue(warning.contains("[at FBound.kt:"), "warning was: $warning")

        // A sibling declaration in the same file still emits real, usable TASTY -- one unrepresentable
        // declaration doesn't sacrifice the rest of the module.
        assertTrue(
            out.files.contains("kettle/sample/Plain.tasty"),
            "the sibling Plain declaration must still emit TASTY despite MaxOf.maxOf's refusal; files were: ${out.files}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("refused-consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Run3.scala" to
                        """
                        package kettle.consumer
                        object Run3:
                          def run: Int = kettle.sample.MaxOf.maxOf[Int](3, 7)
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            )
        assertFalse(
            compiled.success,
            "expected MaxOf.maxOf to be genuinely ABSENT from Kettle-emitted TASTY, not merely warned about " +
                "and left broken:\n" + compiled.output,
        )
    }
}
