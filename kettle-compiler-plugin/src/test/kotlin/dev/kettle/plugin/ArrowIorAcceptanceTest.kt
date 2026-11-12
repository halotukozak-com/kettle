package dev.kettle.plugin

import dev.kettle.plugin.support.ArrowEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.string.shouldContain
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
        withClue(
            "expected arrow/core/Ior.tasty to be emitted; warnings mentioning Ior: $warnings; " +
                "files: " + ArrowEmittedClasspath.output.files,
        ) {
            ArrowEmittedClasspath.emittedTasty("Ior").shouldBeTrue()
        }
        // The companion-object-member model: Left/Right/Both live inside Ior's own .tasty file.
        withClue("expected NO separate Both.tasty; files: " + ArrowEmittedClasspath.output.files) {
            ArrowEmittedClasspath.emittedTasty("Both").shouldBeFalse()
        }

        // `public typealias IorNel<A, B> = Ior<Nel<A>, B>` (Ior.kt line 15) is a GENERIC typealias. A
        // top-level typealias IS extracted (KTypeAliasDecl on KFileDecl) and routed through the mapper,
        // which maps a generic alias but refuses this one with a located, categorized diagnostic: its target
        // mentions the generic value class NonEmptyList. It is never silently dropped and never emitted:
        // no `.tasty`, one diagnostic that names it.
        withClue("IorNel is a typealias and must not have its own .tasty") {
            ArrowEmittedClasspath.emittedTasty("IorNel").shouldBeFalse()
        }
        // "IorNel" as a substring also matches `toIorNel` (an ordinary FUNCTION returning the IorNel alias)
        // -- it is refused because its real return type contains a @JvmInline
        // value class (NonEmptyList); excluded here by name so the remaining warning is the alias's own.
        val iorNelWarnings = ArrowEmittedClasspath.warningsMentioning("IorNel").filterNot { "toIorNel" in it }
        iorNelWarnings shouldHaveSize 1
        withClue("expected the IorNel diagnostic to be the located refusal naming its value-class target: $iorNelWarnings") {
            iorNelWarnings.single() shouldContain "type alias arrow.core.IorNel"
            iorNelWarnings.single() shouldContain "arrow.core.NonEmptyList is a @JvmInline value class"
        }
    }
}
