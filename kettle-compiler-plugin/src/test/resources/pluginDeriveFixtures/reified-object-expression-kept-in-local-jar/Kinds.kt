package kettle.sample

inline fun <reified T> isKind(x: Any?): Boolean {
    val probe = object {
        fun test() = x is T
    }
    return probe.test()
}

fun directKinds(): String = listOf(
    isKind<String>("s"),
    isKind<String>(1),
    isKind<Int>(5),
    isKind<Int>(null),
).joinToString(",")
