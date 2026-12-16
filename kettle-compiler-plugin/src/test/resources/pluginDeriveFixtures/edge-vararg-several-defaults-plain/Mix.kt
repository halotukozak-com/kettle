package kettle.sample

fun mix(head: String, count: Int = 2, tag: String = "t", extra: Int = 5, vararg rest: Int): String =
    "$head$count$tag$extra" + rest.joinToString("+")
