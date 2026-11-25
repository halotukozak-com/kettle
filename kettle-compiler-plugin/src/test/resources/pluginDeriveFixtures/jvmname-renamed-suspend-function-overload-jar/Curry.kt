package kettle.sample

fun <A, B, C, R> curried(f: (A, B, C) -> R): (A) -> (B) -> (C) -> R = { a -> { b -> { c -> f(a, b, c) } } }

@JvmName("curriedEffect")
fun <A, B, R> curried(f: suspend (A, B) -> R): String = "effect"

fun <P, R> partially(f: (P, P, P) -> R, p: P): String = "plain:" + f(p, p, p)

@JvmName("partiallyEffect")
fun <P, R> partially(f: suspend (P, P) -> R, p: P): String = "effect"
