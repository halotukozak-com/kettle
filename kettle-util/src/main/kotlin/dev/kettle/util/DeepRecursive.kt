package dev.kettle.util

suspend fun <A, B, R> DeepRecursiveScope<Pair<A, B>, R>.callRecursive(a: A, b: B): R = callRecursive(Pair(a, b))

suspend fun <A, B, C, R> DeepRecursiveScope<Triple<A, B, C>, R>.callRecursive(
    a: A,
    b: B,
    c: C,
): R = callRecursive(Triple(a, b, c))

@Suppress("UnusedReceiverParameter", "unused")
@Deprecated(
    level = DeprecationLevel.ERROR,
    message =
        "'invoke' should not be called from DeepRecursiveScope. " +
            "Use 'callRecursive' to do recursion in the heap instead of the call stack.",
    replaceWith = ReplaceWith("this.callRecursive(value)"),
)
fun <A, B, R> DeepRecursiveScope<Pair<A, B>, R>.invoke(a: A, b: B): R =
    throw UnsupportedOperationException("Should not be called from DeepRecursiveScope")

@Suppress("UnusedReceiverParameter", "unused")
@Deprecated(
    level = DeprecationLevel.ERROR,
    message =
        "'invoke' should not be called from DeepRecursiveScope. " +
            "Use 'callRecursive' to do recursion in the heap instead of the call stack.",
    replaceWith = ReplaceWith("this.callRecursive(value)"),
)
fun <A, B, C, R> DeepRecursiveScope<Triple<A, B, C>, R>.invoke(
    a: A,
    b: B,
    c: C,
): R = throw UnsupportedOperationException("Should not be called from DeepRecursiveScope")

operator fun <A, B, R> DeepRecursiveFunction<Pair<A, B>, R>.invoke(a: A, b: B): R = invoke(Pair(a, b))

operator fun <A, B, C, R> DeepRecursiveFunction<Triple<A, B, C>, R>.invoke(
    a: A,
    b: B,
    c: C,
): R = invoke(Triple(a, b, c))
