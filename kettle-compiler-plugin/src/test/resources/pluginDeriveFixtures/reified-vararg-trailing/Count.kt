package kettle.sample

inline fun <reified T> countOf(vararg xs: Any?): Int = xs.count { it is T }

inline fun <reified T> countAfter(prefix: String, vararg xs: Any?): String = prefix + xs.count { it is T }
