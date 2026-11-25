package kettle.sample

inline fun <reified T> isNullable(value: Any?): Boolean = value is T?

inline fun <reified T> isNotNullable(value: Any?): Boolean = value !is T?

inline fun <reified T> describe(value: Any?): String =
    when (value) {
        is T? -> "in"
        else -> "out"
    }

fun kotlinDirect(): String =
    listOf(
        isNullable<String>(null),
        isNullable<String>("s"),
        isNullable<String>(7),
        isNullable<Int>(null),
        isNullable<Int>(7),
        isNullable<Int>("7"),
        isNullable<String?>(null),
        isNullable<String?>("s"),
        isNullable<String?>(7),
        isNotNullable<String>(null),
        isNotNullable<String>("s"),
        isNotNullable<String>(7),
        describe<String>(null),
        describe<String>("s"),
        describe<String>(7),
    ).joinToString(",")
