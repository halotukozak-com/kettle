package halotukozak.kettle.plugin.fixture

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

/** The fixture run passed; the failure text carries the runner's failure explanation. */
fun havePassed(): Matcher<PluginDeriveFixtureResult> = Matcher { result ->
    MatcherResult(
        result.passed,
        { "fixture run failed:\n${result.failureMessage}" },
        { "fixture run should have failed but passed" },
    )
}

fun PluginDeriveFixtureResult.shouldHavePassed() {
    this should havePassed()
}
