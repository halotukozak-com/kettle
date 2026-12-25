package kettle.sample.concrete

inline fun <reified T> isOfType(value: Any?): Boolean = value is T

inline fun <reified T> stringOrT(value: Any?): Boolean = isOfType<String>(value) || isOfType<T>(value)

inline fun <reified T> fixedOnly(value: Any?): Boolean = isOfType<Int>(value)

fun expectedConcrete(): String =
    listOf(stringOrT<Int>("a"), stringOrT<Int>(1), stringOrT<Int>(1.5), fixedOnly<Long>(3)).joinToString(",")
