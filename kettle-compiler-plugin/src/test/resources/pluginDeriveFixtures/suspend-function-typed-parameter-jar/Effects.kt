package kettle.sample

fun <A, B, R> describe(f: suspend (A, B) -> R): String = "effect"

fun <P> repeatTwice(f: suspend (P) -> P, p: P): String = "twice:" + p

class Runner {
    fun <A> label(f: suspend (A) -> String, a: A): String = "runner:" + a
}
