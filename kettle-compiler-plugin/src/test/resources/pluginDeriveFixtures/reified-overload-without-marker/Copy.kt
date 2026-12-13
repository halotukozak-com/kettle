package kettle.sample

class Tagged<T>(val value: T, val label: String)

inline fun <reified T : Any> tagged(value: T, label: String = T::class.java.simpleName): Tagged<T> = Tagged(value, label)

inline fun <reified T : Any> tagged(label: String = T::class.java.simpleName, make: () -> T): Tagged<T> = Tagged(make(), label)
