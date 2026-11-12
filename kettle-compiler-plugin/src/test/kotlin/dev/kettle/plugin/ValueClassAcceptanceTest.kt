package dev.kettle.plugin

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * `@JvmInline value class` acceptance cases that derive and execute Kotlin source live in the
 * `pluginDeriveFixtures/valueclass-*` fixture folders; only the baseline-resource check, which compiles
 * nothing, stays here.
 */
class ValueClassAcceptanceTest {
    /**
     * The Arrow `@JvmInline value class` refusal count in `ARROW-COVERAGE-BASELINE.md` must not move: none
     * of the value-class guards (nullable / non-primitive-underlying / interface-impl / `kotlin.Result`)
     * touch Arrow's value-class cohort, which is entirely `NonEmptyList`/`NonEmptySet` (collection
     * underlying, refused by the allowlist, unchanged here).
     *
     * This count was **111** before 5 `NonEmptyList` `compareTo`/`minBy`/... refusals were re-categorized
     * from `@JvmInline value class` to `f-bounded method type parameter`, leaving the row at **106**. It
     * must stay at 106.
     */
    @Test
    fun `the Arrow JvmInline value-class refusal count in the baseline stays unmoved`() {
        val text = withClue("ARROW-COVERAGE-BASELINE.md was not found on the test classpath") {
            javaClass.getResourceAsStream("/arrow/ARROW-COVERAGE-BASELINE.md").shouldNotBeNull()
        }.bufferedReader().readText()
        val row = Regex("""^\|\s*@JvmInline value class\s*\|\s*(\d+)\s*\|$""", RegexOption.MULTILINE).find(text)
        withClue(
            "the Arrow @JvmInline value class refusal count moved -- was 111 pre-Phase-16, 106 since; " +
                "17-03's guards must not un-refuse any Arrow value class",
        ) {
            row?.groupValues?.get(1) shouldBe "106"
        }
    }
}
