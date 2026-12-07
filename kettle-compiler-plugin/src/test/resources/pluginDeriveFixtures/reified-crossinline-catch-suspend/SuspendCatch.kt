package kettle.sample.suspendcatch

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

class Raise<in E>(val label: String) {
    fun note(e: Throwable): String = label + ":" + e.message
}

class Effect<E, out A>(val body: suspend Raise<E>.() -> A) {
    fun run(raise: Raise<E>): A {
        var outcome: Result<A>? = null
        body.startCoroutine(raise, Continuation(EmptyCoroutineContext) { outcome = it })
        return outcome!!.getOrThrow()
    }
}

inline fun <E, reified T : Throwable, A> Effect<E, A>.catchOnly(
    crossinline recover: suspend Raise<E>.(T) -> A,
): Effect<E, A> =
    Effect {
        try {
            body(this)
        } catch (t: Throwable) {
            if (t is T) recover(t) else throw t
        }
    }

fun boomEffect(): Effect<String, String> = Effect { throw IllegalStateException("boom") }

fun fineEffect(): Effect<String, String> = Effect { "fine" }

fun kotlinDirect(): String {
    val matching = boomEffect().catchOnly<String, IllegalStateException, String> { e -> note(e) }.run(Raise("caught"))
    val passthrough = fineEffect().catchOnly<String, IllegalStateException, String> { e -> note(e) }.run(Raise("caught"))
    val mismatch =
        try {
            boomEffect().catchOnly<String, java.io.IOException, String> { e -> note(e) }.run(Raise("caught"))
        } catch (e: IllegalStateException) {
            "rethrown " + e.message
        }
    return listOf(matching, passthrough, mismatch).joinToString(",")
}
