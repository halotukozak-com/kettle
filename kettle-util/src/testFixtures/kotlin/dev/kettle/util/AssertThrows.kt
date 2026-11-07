package dev.kettle.util

import org.junit.jupiter.api.Assertions

/**
 * Asserts that [executable] throws a [T] (or a subtype of it) and returns that exception; fails the test when
 * it throws nothing or something else. [executable] may end in any non-null expression: its result is
 * discarded, so a call such as `"x".toInt()` needs no wrapping to satisfy the return-value checker.
 */
@IgnorableReturnValue
inline fun <reified T : Throwable> assertThrows(noinline executable: () -> Any): T =
    Assertions.assertThrows(T::class.java) { val _ = executable() }
