package halotukozak.kettle.emitter.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private val EXHAUSTIVENESS_OR_MATCH = Regex("exhaustiv|match", RegexOption.IGNORE_CASE)

/** The compiler output names exhaustiveness or the match itself, as a non-exhaustive match diagnostic does. */
fun reportNonExhaustiveMatch(): Matcher<String> = Matcher { output ->
    MatcherResult(
        EXHAUSTIVENESS_OR_MATCH.containsMatchIn(output),
        { "expected the diagnostic to mention exhaustiveness or the match itself, output was:\n$output" },
        { "expected the diagnostic not to mention exhaustiveness or the match, output was:\n$output" },
    )
}

/** Asserts the compiler output is a non-exhaustive match diagnostic. */
@IgnorableReturnValue
fun String.shouldReportNonExhaustiveMatch(): String = apply { this should reportNonExhaustiveMatch() }
