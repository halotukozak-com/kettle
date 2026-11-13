package halotukozak.kettle.mapper.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

private fun List<String>.containingAll(fragments: Array<out String>): List<String> =
    filter { diagnostic -> fragments.all { it in diagnostic } }

/** At least one diagnostic contains every one of [fragments]. */
fun haveDiagnosticContaining(vararg fragments: String): Matcher<List<String>> = Matcher { diagnostics ->
    MatcherResult(
        diagnostics.containingAll(fragments).isNotEmpty(),
        { "expected a diagnostic containing all of ${fragments.toList()} but diagnostics were: $diagnostics" },
        {
            "expected no diagnostic containing all of ${fragments.toList()} but found: " +
                "${diagnostics.containingAll(fragments)}"
        },
    )
}

/** Asserts at least one diagnostic contains every one of [fragments]. */
fun List<String>.shouldHaveDiagnosticContaining(vararg fragments: String) {
    this should haveDiagnosticContaining(*fragments)
}

/** Asserts no diagnostic contains all of [fragments] together. */
fun List<String>.shouldHaveNoDiagnosticContaining(vararg fragments: String) {
    this shouldNot haveDiagnosticContaining(*fragments)
}
