package halotukozak.kettle.gradle.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

/** No classpath entry matched the denylisted tool artifact [denied], i.e. nothing leaked onto [scope]. */
fun haveNoToolLeak(denied: String, scope: String): Matcher<List<String>> = Matcher { hits ->
    MatcherResult(
        hits.isEmpty(),
        { "tool artifact '$denied' should not leak onto $scope but matched ${hits.size} entries: $hits" },
        { "tool artifact '$denied' should leak onto $scope but matched no entries" },
    )
}

/** Asserts [this] (the classpath entries that matched the denylisted [denied]) is empty. */
@IgnorableReturnValue
fun List<String>.shouldNotLeakToolEntry(denied: String, scope: String): List<String> =
    apply { this should haveNoToolLeak(denied, scope) }
