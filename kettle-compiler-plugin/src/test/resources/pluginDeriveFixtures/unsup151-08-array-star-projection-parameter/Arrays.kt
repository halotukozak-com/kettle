package kettle.sample

fun size(a: Array<*>): Int = a.size

fun first(a: Array<*>): Any? = a.firstOrNull()

fun same(a: Array<*>, b: Array<String>): Boolean = a.size == b.size
