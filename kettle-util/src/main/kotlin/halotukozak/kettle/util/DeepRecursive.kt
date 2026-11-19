package halotukozak.kettle.util

public typealias DeepRecursiveFunction2<A, B, R> = DeepRecursiveFunction<Pair<A, B>, R>
public typealias DeepRecursiveFunction3<A, B, C, R> = DeepRecursiveFunction<Triple<A, B, C>, R>

internal typealias DeepRecursiveScope2<A, B, R> = DeepRecursiveScope<Pair<A, B>, R>
internal typealias DeepRecursiveScope3<A, B, C, R> = DeepRecursiveScope<Triple<A, B, C>, R>

public suspend fun <A, B, R> DeepRecursiveScope2<A, B, R>.callRecursive(a: A, b: B): R = callRecursive(Pair(a, b))

public suspend fun <A, B, C, R> DeepRecursiveScope<Triple<A, B, C>, R>.callRecursive(
    a: A,
    b: B,
    c: C,
): R = callRecursive(Triple(a, b, c))

public suspend fun <T, R, A, B, S> DeepRecursiveScope<T, R>.callRecursive(
    function: DeepRecursiveFunction2<A, B, S>,
    a: A,
    b: B,
): S = function.callRecursive(Pair(a, b))

public suspend fun <T, R, A, B, C, S> DeepRecursiveScope<T, R>.callRecursive(
    function: DeepRecursiveFunction3<A, B, C, S>,
    a: A,
    b: B,
    c: C,
): S = function.callRecursive(Triple(a, b, c))

// The receiver only selects the overload and the body is never reached, so both inspections fire by design.
@Suppress("UnusedReceiverParameter", "unused")
@Deprecated(
    level = DeprecationLevel.ERROR,
    message = "'invoke' should not be called from DeepRecursiveScope. " +
        "Use 'callRecursive' to do recursion in the heap instead of the call stack.",
    replaceWith = ReplaceWith("this.callRecursive(value)"),
)
public fun <A, B, R> DeepRecursiveScope2<A, B, R>.invoke(a: A, b: B): R =
    throw UnsupportedOperationException("Should not be called from DeepRecursiveScope")

// The receiver only selects the overload and the body is never reached, so both inspections fire by design.
@Suppress("UnusedReceiverParameter", "unused")
@Deprecated(
    level = DeprecationLevel.ERROR,
    message = "'invoke' should not be called from DeepRecursiveScope. " +
        "Use 'callRecursive' to do recursion in the heap instead of the call stack.",
    replaceWith = ReplaceWith("this.callRecursive(value)"),
)
public fun <A, B, C, R> DeepRecursiveScope3<A, B, C, R>.invoke(
    a: A,
    b: B,
    c: C,
): R = throw UnsupportedOperationException("Should not be called from DeepRecursiveScope")

public operator fun <A, B, R> DeepRecursiveFunction2<A, B, R>.invoke(a: A, b: B): R = invoke(Pair(a, b))

public operator fun <A, B, C, R> DeepRecursiveFunction3<A, B, C, R>.invoke(
    a: A,
    b: B,
    c: C,
): R = invoke(Triple(a, b, c))

public fun <T, R> DeepRecursiveFunction<T, R>.asExtension(): (T.() -> R) = {
    this@asExtension(this)
}
