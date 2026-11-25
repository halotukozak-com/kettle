package kettle.sample

open class Outcome<out E, out A> {
    companion object {
        @JvmStatic
        inline fun <reified T : Throwable, R> catchOrThrow(f: () -> R): Outcome<T, R> =
            catching<T, R, Outcome<T, R>>(f, ::Done, ::Failed)
    }
}

class Done<out A>(val value: A) : Outcome<Nothing, A>() {
    override fun toString(): String = "Done($value)"
}

class Failed<out E>(val error: E) : Outcome<E, Nothing>() {
    override fun toString(): String = "Failed($error)"
}

inline fun <A, B> catchAll(block: () -> A, transform: (A) -> B, catch: (Throwable) -> B): B =
    try {
        transform(block())
    } catch (e: Throwable) {
        catch(e)
    }

inline fun <reified T : Throwable, A, B> catching(block: () -> A, transform: (A) -> B, catch: (T) -> B): B =
    catchAll(block, transform) { t: Throwable -> if (t is T) catch(t) else throw t }
