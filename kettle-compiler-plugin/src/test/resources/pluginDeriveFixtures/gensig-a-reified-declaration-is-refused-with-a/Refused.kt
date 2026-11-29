package kettle.sample

inline fun <reified T> nameOf(values: List<Any?>): String = values.filterIsInstance<T>().toString()
