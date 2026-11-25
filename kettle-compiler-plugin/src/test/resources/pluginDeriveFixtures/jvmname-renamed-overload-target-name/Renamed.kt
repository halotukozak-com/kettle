package kettle.sample

class Box<T>(val label: String)

fun Box<Int>.total(step: (Int) -> Int): String = "int:" + label + ":" + step(1)

@JvmName("totalText")
fun Box<String>.total(step: (String) -> Int): String = "text:" + label + ":" + step("ab")

fun joined(items: List<Int>, render: (Int) -> String): String = "ints:" + items.joinToString(",") { render(it) }

@JvmName("joinedText")
fun joined(items: List<String>, render: (String) -> String): String = "texts:" + items.joinToString(",") { render(it) }

fun Box<Int>.describe(prefix: String): String = "int:" + label + ":" + prefix

@JvmName("describeText")
fun Box<String>.describe(prefix: String = "p"): String = "text:" + label + ":" + prefix
