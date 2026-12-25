package kettle.sample

inline fun <reified T : Any> items(value: T, crossinline pick: (Int) -> String): () -> String =
    { T::class.java.simpleName + ":" + pick(arrayOf<Any?>(value, T::class.java).size) }

inline fun <reified T : Any> kindOf(value: T): String = T::class.java.simpleName
