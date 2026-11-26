package kettle.sample

inline fun <R> splitRun(crossinline f: () -> R): R = Runnable { f() }.let { f() }

inline fun <reified T> viaCrossinline(x: Any?): Boolean = splitRun { x is T }

inline fun <reified T> viaObject(x: Any?): Boolean = object { fun test(): Boolean = x is T }.test()

fun greet(name: String): String = "hello " + name
