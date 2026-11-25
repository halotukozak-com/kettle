package kettle.sample

class Raise<in E>(val label: String) {
    fun note(e: Throwable): String = label + ":" + e.message
}

class Either<out L, out R>(val left: L?, val right: R?, val isRight: Boolean) {
    override fun toString(): String = if (isRight) "Right($right)" else "Left($left)"
}

inline fun <L, R, L2> Either<L, R>.recover(recover: (L) -> Either<L2, R>): Either<L2, R> =
    if (isRight) Either(null, right, true) else recover(left as L)

inline fun <E, reified T : Throwable, A> Either<Throwable, A>.catchOnly(catch: Raise<E>.(T) -> A): Either<E, A> =
    recover { e ->
        if (e is T) Either(null, Raise<E>("caught").catch(e), true) else throw e
    }

fun greet(name: String): String = "hello " + name
