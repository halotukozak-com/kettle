package kettle.sample

inline fun <reified T : Any> mk(name: String = "n", count: Int = 1, tag: String = "d", extra: Int = 5, vararg rest: Int): String =
    "$name$count$tag$extra" + rest.joinToString("+") + ":" + T::class.java.simpleName
