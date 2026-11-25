package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.ArrowEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import org.junit.jupiter.api.Test

/**
 * **What this proves:** real `arrow.core.Ior` sealed-hierarchy support beyond `Either`'s two branches: a
 * genuine THREE-case hierarchy (upstream `arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/Ior.kt` at the pinned commit, lines
 * 308/314/320) whose `Both` branch carries TWO fields (`leftValue`, `rightValue`). Like `Either`, `Ior.Left`/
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

        // `public typealias IorNel<A, B> = Ior<Nel<A>, B>` (Ior.kt line 15) is a generic typealias whose target
        // mentions the generic value class NonEmptyList. A generic value class is derivable now, so the alias is
        // mapped without a diagnostic; being an alias it still has no .tasty of its own.
        withClue("IorNel is a typealias and must not have its own .tasty") {
            ArrowEmittedClasspath.emittedTasty("IorNel").shouldBeFalse()
        }
        // "IorNel" as a substring also matches `toIorNel` (an ordinary FUNCTION returning the alias), which keeps
        // its own refusal for the direct value-class return position; excluded by name.
        val iorNelWarnings = ArrowEmittedClasspath.warningsMentioning("IorNel").filterNot { "toIorNel" in it }
        withClue("the IorNel alias must derive without a diagnostic: $iorNelWarnings") {
            iorNelWarnings.shouldBeEmpty()
        }
    }
}
