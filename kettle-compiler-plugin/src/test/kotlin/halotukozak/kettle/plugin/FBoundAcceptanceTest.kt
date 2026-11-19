package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.testing.shouldHaveEntryContainingAll
import halotukozak.kettle.plugin.testing.shouldHaveNoEntryContaining
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A class-level applied bound that is one of several bounds (`Ranked`) stays refused with a located
 * diagnostic, while a multi-bound of plain traits is unaffected. The consumer-side coverage of class-level
 * and method-level F-bounds (`Sorter`, `Builder`, `Labeled`, `MaxOf`) lives in the `fbound-*` plugin-derive
 * fixtures.
 */
class FBoundAcceptanceTest {
    companion {
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
                fun beats(other: T): Boolean = value.compareTo(other) > 0
            }

            class Plain(val n: Int)

            interface Named
            interface Aged

            class PlainMultiBound<T>(val value: T) where T : Named, T : Aged
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "FBound.kt" to FIXTURE_SOURCE.trimIndent())

    // KNOWN-GAP-UPSTREAM: End-to-end refusal of Ranked multi-bound class; flips when scala/scala3#27176 is fixed upstream; https://github.com/scala/scala3/issues/27176
    @Test
    fun `a class-level applied bound that is one of several bounds is refused with a located diagnostic`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)

        out.kettleWarnings.shouldHaveEntryContainingAll("Ranked", "[at FBound.kt:")
        println("[FBoundAcceptanceTest] Ranked diagnostic: " + out.kettleWarnings.first { "Ranked" in it })

        // The module still compiled -- KettleEmittedClasspath.from itself asserts attribution.total > 0 --
        // and the sibling, non-type-parameterized declaration still emitted real TASTY.
        out.files shouldContain "kettle/sample/Plain.tasty"
        out.kettleWarnings.filter { "Plain." in it || ".Plain:" in it }.shouldBeEmpty()
    }

    @Test
    fun `a class-level multi-bound of PLAIN (non-applied) traits is unaffected`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)

        out.kettleWarnings shouldHaveNoEntryContaining "PlainMultiBound"
        out.files shouldContain "kettle/sample/PlainMultiBound.tasty"

        // The plain-trait class-level multi-bound regression pins (IntersectionBoundGroundTruthTest.kt /
        // IntersectionBoundShapeAcceptanceTest.kt) operate at a DIFFERENT layer -- hand-built Scala3 IR
        // straight into the emitter, bypassing this mapper-level guard entirely -- so this JVM-process test
        // cannot observe their working-tree state directly.
    }
}
