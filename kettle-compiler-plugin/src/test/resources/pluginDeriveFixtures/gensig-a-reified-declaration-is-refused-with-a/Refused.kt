package kettle.sample

inline fun <reified T> nameOf(value: T): String = T::class.simpleName ?: "?"
