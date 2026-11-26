package kettle.sample

inline fun <reified T> isKind(x: Any?): Boolean = object {
    fun test() = x is T
}.test()

fun directKinds(): String = listOf(
    isKind<String>("s"),
    isKind<String>(1),
    isKind<Int>(5),
    isKind<Int>(null),
    isKind<CharSequence>(StringBuilder("b")),
).joinToString(",")
