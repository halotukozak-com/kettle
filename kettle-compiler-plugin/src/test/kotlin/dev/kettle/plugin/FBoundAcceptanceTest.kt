package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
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

    @Test
    fun `a class-level applied bound that is one of several bounds is refused with a located diagnostic`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertTrue(
            out.kettleWarnings.any { "Ranked" in it && "[at FBound.kt:" in it },
            "expected a located diagnostic naming Ranked + a source line; got:\n$warningsText",
        )
        println("[FBoundAcceptanceTest] Ranked diagnostic: " + out.kettleWarnings.first { "Ranked" in it })

        // The module still compiled -- KettleEmittedClasspath.from itself asserts attribution.total > 0 --
        // and the sibling, non-type-parameterized declaration still emitted real TASTY.
        assertTrue(
            "kettle/sample/Plain.tasty" in out.files,
            "the sibling Plain declaration must still emit TASTY despite Ranked's refusal; files were: ${out.files}",
        )
        assertFalse(
            out.kettleWarnings.any { "Plain." in it || ".Plain:" in it },
            "the unrelated sibling Plain must not itself be refused; got:\n$warningsText",
        )
    }

    @Test
    fun `a class-level multi-bound of PLAIN (non-applied) traits is unaffected`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertFalse(
            out.kettleWarnings.any { "PlainMultiBound" in it },
            "a class-level bound consisting ONLY of plain (non-applied) traits must NOT be refused by the " +
                "applied-bound guard; got:\n$warningsText",
        )
        assertTrue(
            "kettle/sample/PlainMultiBound.tasty" in out.files,
            "PlainMultiBound must still emit real TASTY; files were: ${out.files}",
        )

        // The plain-trait class-level multi-bound regression pins (IntersectionBoundGroundTruthTest.kt /
        // IntersectionBoundShapeAcceptanceTest.kt) operate at a DIFFERENT layer -- hand-built Scala3 IR
        // straight into the emitter, bypassing this mapper-level guard entirely -- so this JVM-process test
        // cannot observe their working-tree state directly.
    }
}
