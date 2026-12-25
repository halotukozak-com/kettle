package kettle.sample

inline fun <reified T : Any> refEq(value: T, vararg excludeFields: String): String =
    "${T::class.java.simpleName}:${value}:${java.nio.file.Paths.get("p", *excludeFields).joinToString("+")}"

inline fun <reified T : Any> kindOf(value: T): String = T::class.java.simpleName
