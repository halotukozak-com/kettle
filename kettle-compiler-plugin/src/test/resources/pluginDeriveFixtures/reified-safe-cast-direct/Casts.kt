package kettle.sample

inline fun <reified T> asOrNull(value: Any?): T? = value as? T

inline fun <reified T : Number> numberOrDefault(value: Any?): Number = (value as? T) ?: 0
