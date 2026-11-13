package halotukozak.kettle.plugin.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

/** Some entry contains every needle; the failure text lists the entries searched. */
fun haveEntryContainingAll(vararg needles: String): Matcher<List<String>> = Matcher { entries ->
    val wanted = needles.toList()
    MatcherResult(
        entries.any { entry -> wanted.all { it in entry } },
        {
            "expected an entry containing $wanted but none of ${entries.size} entries did:\n" +
                entries.joinToString("\n")
        },
        { "expected no entry containing $wanted but found one among:\n${entries.joinToString("\n")}" },
    )
}

/** No entry contains the needle; the failure text lists the offending entries. */
fun haveNoEntryContaining(needle: String): Matcher<List<String>> = Matcher { entries ->
    val offenders = entries.filter { needle in it }
    MatcherResult(
        offenders.isEmpty(),
        { "expected no entry containing \"$needle\" but found ${offenders.size}:\n${offenders.joinToString("\n")}" },
        { "expected an entry containing \"$needle\" but none of ${entries.size} entries did" },
    )
}

fun List<String>.shouldHaveEntryContainingAll(vararg needles: String) {
    this should haveEntryContainingAll(*needles)
}

infix fun List<String>.shouldHaveNoEntryContaining(needle: String) {
    this should haveNoEntryContaining(needle)
}
