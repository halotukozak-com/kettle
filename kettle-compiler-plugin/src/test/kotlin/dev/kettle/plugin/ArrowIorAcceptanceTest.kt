package dev.kettle.plugin

import dev.kettle.plugin.support.ArrowEmittedClasspath
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * **What this proves:** real `arrow.core.Ior` sealed-hierarchy support beyond `Either`'s two branches: a
 * genuine THREE-case hierarchy (`kettle-compiler-plugin/src/test/resources/arrow/arrow/core/Ior.kt` lines
 * ~308/314/320) whose `Both` branch carries TWO fields (`leftValue`, `rightValue`). Like `Either`, `Ior.Left`/
 * `Ior.Right`/`Ior.Both` are nested inside `Ior`'s own class body and run at the FULL companion-object-member
 * scope — no reduced-scope fallback needed.
 *
 * The consumer-side cases (construct/read, match, variance, execution) live in the `arrowior-*` folders under
 * `pluginDeriveFixtures/`; the tests here inspect the emitted file list and diagnostics.
 */
class ArrowIorAcceptanceTest {
    @Test
    fun `what kettle emitted for arrow Ior`() {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Ior")
        assertTrue(
            ArrowEmittedClasspath.emittedTasty("Ior"),
            "expected arrow/core/Ior.tasty to be emitted; warnings mentioning Ior: $warnings; " +
                "files: " + ArrowEmittedClasspath.output.files,
        )
        // The companion-object-member model: Left/Right/Both live inside Ior's own .tasty file.
        assertFalse(
            ArrowEmittedClasspath.emittedTasty("Both"),
            "expected NO separate Both.tasty; files: " + ArrowEmittedClasspath.output.files,
        )

        // `public typealias IorNel<A, B> = Ior<Nel<A>, B>` (Ior.kt line 15) is a GENERIC typealias. A
        // top-level typealias IS extracted (KTypeAliasDecl on KFileDecl) and routed through the mapper,
        // which REFUSES a generic alias with a located, categorized diagnostic -- a Scala 3 generic alias
        // needs a type lambda (LAMBDAtpt) whose TASTY shape Kettle has not measured. It is never silently
        // dropped and never emitted: no `.tasty`, one diagnostic that names it.
        assertFalse(
            ArrowEmittedClasspath.emittedTasty("IorNel"),
            "IorNel is a typealias and must not have its own .tasty",
        )
        // "IorNel" as a substring also matches `toIorNel` (an ordinary FUNCTION returning the IorNel alias)
        // -- it is refused because its real return type contains a @JvmInline
        // value class (NonEmptyList); excluded here by name so the remaining warning is the alias's own.
        val iorNelWarnings = ArrowEmittedClasspath.warningsMentioning("IorNel").filterNot { "toIorNel" in it }
        assertEquals(
            1,
            iorNelWarnings.size,
            "expected exactly one diagnostic — the generic-typealias refusal naming IorNel: $iorNelWarnings",
        )
        assertTrue(
            "type alias arrow.core.IorNel" in iorNelWarnings.single() &&
                "type lambda" in iorNelWarnings.single(),
            "expected the IorNel diagnostic to be the located generic-typealias refusal: $iorNelWarnings",
        )
    }
}
