package kettle.sample.eagercatch

class Raise<in E>(val label: String) {
    fun note(e: Throwable): String = label + ":" + e.message
}

typealias EagerEffect<E, A> = Raise<E>.() -> A

inline fun <E, A> eagerEffect(noinline block: Raise<E>.() -> A): EagerEffect<E, A> = block

inline fun <A> catchAll(block: () -> A, recover: (Throwable) -> A): A =
    try {
        block()
    } catch (t: Throwable) {
        recover(t)
    }

inline fun <reified T : Throwable, A> catchTyped(block: () -> A, recover: (T) -> A): A =
    catchAll(block) { t -> if (t is T) recover(t) else throw t }

inline fun <reified T : Throwable, E, A> EagerEffect<E, A>.catchOnly(
    crossinline recover: Raise<E>.(T) -> A,
): EagerEffect<E, A> = eagerEffect { catchTyped({ this@catchOnly(this) }) { t: T -> recover(t) } }

fun <A> later(f: () -> A): () -> A = f

inline fun <A> kept(noinline f: () -> A): () -> A = f

inline fun <reified T> checkLater(x: Any?): () -> Boolean = later { x is T }

inline fun <reified T> checkKept(x: Any?): () -> Boolean = kept { x is T }

fun greet(name: String): String = "hello " + name

fun kotlinDirect(): String {
    val boom: EagerEffect<String, String> = { throw IllegalStateException("boom") }
    val fine: EagerEffect<String, String> = { "fine" }
    val matching = boom.catchOnly<IllegalStateException, String, String> { e -> note(e) }(Raise("caught"))
    val passthrough = fine.catchOnly<IllegalStateException, String, String> { e -> note(e) }(Raise("caught"))
    val mismatch =
        try {
            boom.catchOnly<java.io.IOException, String, String> { e -> note(e) }(Raise("caught"))
        } catch (e: IllegalStateException) {
            "rethrown " + e.message
        }
    val checks = listOf(checkLater<String>("a")(), checkLater<String>(1)(), checkKept<Int>(1)(), checkKept<Int>("a")())
    return (listOf(matching, passthrough, mismatch) + checks).joinToString(",")
}
