package kettle.sample

inline fun <R> splitRun(crossinline f: () -> R): R = Runnable { f() }.let { f() }

inline fun <reified T> viaCrossinline(x: Any?): Boolean = splitRun { x is T }

fun kotlinDirect(): String =
    listOf(viaCrossinline<String>("a"), viaCrossinline<String>(1), viaCrossinline<Int>(1)).joinToString(",")
