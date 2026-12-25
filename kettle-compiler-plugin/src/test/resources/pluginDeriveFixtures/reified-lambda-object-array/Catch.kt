package kettle.sample

class Raise<in E>(val label: String) {
    fun note(e: Throwable): String = label + ":" + e.message
}

inline fun <E, reified T : Throwable, A> ((Raise<E>) -> A).catchOnly(crossinline recover: Raise<E>.(T) -> A): (Raise<E>) -> A =
    { raise ->
        try {
            this(raise)
        } catch (t: Throwable) {
            if (t is T && arrayOf<Any?>(raise, t).size == 2) raise.recover(t) else throw t
        }
    }

fun greet(name: String): String = "hello " + name

fun kotlinDirect(): String {
    val boom: (Raise<String>) -> String = { throw IllegalStateException("boom") }
    val fine: (Raise<String>) -> String = { "fine" }
    val matching = boom.catchOnly<String, IllegalStateException, String> { e -> note(e) }(Raise("caught"))
    val passthrough = fine.catchOnly<String, IllegalStateException, String> { e -> note(e) }(Raise("caught"))
    val mismatch =
        try {
            boom.catchOnly<String, java.io.IOException, String> { e -> note(e) }(Raise("caught"))
        } catch (e: IllegalStateException) {
            "rethrown " + e.message
        }
    return listOf(matching, passthrough, mismatch).joinToString(",")
}
