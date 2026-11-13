package halotukozak.kettle.plugin.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private fun <K> haveKeyListing(key: K): Matcher<Map<K, *>> = Matcher { map ->
    MatcherResult(
        key in map,
        { "expected a value for key $key but the keys were:\n${map.keys.joinToString("\n")}" },
        { "expected no value for key $key" },
    )
}

/** Asserts [key] is present and returns its value; the failure text lists every key. */
infix fun <K, V : Any> Map<K, V>.shouldHaveValueFor(key: K): V {
    this should haveKeyListing(key)
    return getValue(key)
}

/** Some entry ends with the suffix; the failure text lists the entries searched. */
fun haveEntryEndingWith(suffix: String): Matcher<List<String>> = Matcher { entries ->
    MatcherResult(
        entries.any { it.endsWith(suffix) },
        {
            "expected an entry ending with \"$suffix\" but none of ${entries.size} entries did:\n${entries.joinToString(
                "\n",
            )}"
        },
        { "expected no entry ending with \"$suffix\" but found one among:\n${entries.joinToString("\n")}" },
    )
}

infix fun List<String>.shouldHaveEntryEndingWith(suffix: String) {
    this should haveEntryEndingWith(suffix)
}

/** Exactly one entry contains the needle; the failure text lists the entries searched. */
fun haveSingleEntryContaining(needle: String): Matcher<List<String>> = Matcher { entries ->
    val matching = entries.count { needle in it }
    MatcherResult(
        matching == 1,
        {
            "expected exactly one entry containing \"$needle\" but found $matching among:\n${entries.joinToString(
                "\n",
            )}"
        },
        {
            "expected no single entry containing \"$needle\" but found exactly one among:\n${entries.joinToString(
                "\n",
            )}"
        },
    )
}

/** Asserts exactly one entry contains [needle] and returns it. */
infix fun List<String>.shouldHaveSingleEntryContaining(needle: String): String {
    this should haveSingleEntryContaining(needle)
    return single { needle in it }
}
