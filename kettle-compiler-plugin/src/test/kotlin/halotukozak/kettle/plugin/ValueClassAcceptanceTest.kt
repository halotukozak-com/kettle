package halotukozak.kettle.plugin

import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

/**
 * `@JvmInline value class` acceptance cases that derive and execute Kotlin source live in the
 * `pluginDeriveFixtures/valueclass-*` fixture folders; only the baseline-resource check, which compiles
 * nothing, stays here.
 */
class ValueClassAcceptanceTest {
    /**
     * The Arrow `@JvmInline value class` refusal count in `ARROW-COVERAGE-BASELINE.md` is pinned at 105: the
     * 102 refusals of Arrow's value-class cohort (`NonEmptyList`/`NonEmptySet` and their members, collection
     * underlying, refused by the allowlist) plus the three generic type aliases `Nel`, `EitherNel` and `IorNel`,
     * which are now refused for their `NonEmptyList` target instead of as generic type aliases. The pin guards
     * that no Arrow value-class declaration silently stops being refused while its ABI stays unrepresentable.
     */
    @Test
    fun `the Arrow JvmInline value-class refusal count in the baseline stays unmoved`() {
        val text = withClue("ARROW-COVERAGE-BASELINE.md was not found on the test classpath") {
            javaClass.getResourceAsStream("/arrow/ARROW-COVERAGE-BASELINE.md").shouldNotBeNull()
        }.bufferedReader().readText()
        val row = Regex("""^\|\s*@JvmInline value class\s*\|\s*(\d+)\s*\|$""", RegexOption.MULTILINE).find(text)
        withClue(
            "the Arrow @JvmInline value class refusal count moved -- expected 105 (102 value-class declarations and " +
                "members plus the Nel, EitherNel and IorNel aliases of NonEmptyList); a lower count means an Arrow " +
                "value class stopped being refused",
        ) {
            row?.groupValues?.get(1) shouldEqual "105"
        }
    }
}
