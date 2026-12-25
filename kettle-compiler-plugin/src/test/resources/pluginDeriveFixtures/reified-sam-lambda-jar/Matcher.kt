package kettle.sample.sam

import java.util.function.Predicate

inline fun <reified T : Any> matcher(noinline extra: (T) -> Boolean): Predicate<Any?> =
    Predicate { value -> value is T && extra(value) }

fun expectedMatches(): String {
    val long = matcher<String> { it.length > 2 }
    return listOf(long.test("abc"), long.test("a"), long.test(5), long.test(null)).joinToString(",")
}
