package kettle.sample

inline fun <reified T> asNullableOrNull(value: Any?): T? = value as? T?

inline fun <reified T> asOrNull(value: Any?): T? = value as? T

fun kotlinDirect(): String =
    listOf(
        asNullableOrNull<String>("text"),
        asNullableOrNull<String>(7),
        asNullableOrNull<String>(null),
        asOrNull<Int>(7),
        asOrNull<Int>("7"),
        asOrNull<Int>(7L),
        asOrNull<String?>("text"),
        asOrNull<String?>(7),
        asOrNull<String?>(null),
    ).joinToString(",")
