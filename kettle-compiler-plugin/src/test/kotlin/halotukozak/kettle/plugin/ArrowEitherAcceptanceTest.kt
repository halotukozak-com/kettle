package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.ArrowEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Test

/**
 * Exercises `arrow.core.Either` end to end. Unlike `Option`, `Either.Left`/`Either.Right` are declared
 * nested inside `Either`'s own class body, so this covers nested-subtype emission at full depth: `Left`/
 * `Right` map as members of `Either`'s companion object and are constructed as `Either.Left(...)`/
 * `Either.Right(...)`, matching the synthetic `Outcome.Failure`/`Outcome.Success` fixture elsewhere. Every
 * consumer-side case lives in the `arrow-either-*` and `arroweither-*` folders under
 * `pluginDeriveFixtures/`; the one test here inspects the emitted file list.
 */
class ArrowEitherAcceptanceTest {
    @Test
    fun `what kettle emitted for arrow Either`() {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Either")
        withClue(
            "expected arrow/core/Either.tasty to be emitted; warnings mentioning Either: $warnings; " +
                "files: " + ArrowEmittedClasspath.output.files,
        ) {
            ArrowEmittedClasspath.emittedTasty("Either").shouldBeTrue()
        }
        // Left/Right live inside Either's own .tasty file, never their own, under the companion-object-
        // member model (see NestedSubtypeAcceptanceTest).
        withClue(
            "expected NO separate Left.tasty (08-07 companion-member model); files: " +
                ArrowEmittedClasspath.output.files,
        ) {
            ArrowEmittedClasspath.emittedTasty("Left").shouldBeFalse()
        }
        withClue(
            "expected NO separate Right.tasty (08-07 companion-member model); files: " +
                ArrowEmittedClasspath.output.files,
        ) {
            ArrowEmittedClasspath.emittedTasty("Right").shouldBeFalse()
        }
    }
}
