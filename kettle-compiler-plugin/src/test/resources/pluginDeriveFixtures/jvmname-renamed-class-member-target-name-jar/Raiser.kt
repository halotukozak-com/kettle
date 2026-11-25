package kettle.sample

class Box<T>(val content: T)

class Raiser(val tag: String) {
    fun <K, V> Map<K, Box<V>>.bindAll(): String = "box:" + tag + ":" + keys.sortedBy { it.toString() }.joinToString(",")

    @JvmName("bindAllNullable")
    fun <K, V> Map<K, V?>.bindAll(): String = "nullable:" + tag + ":" + keys.sortedBy { it.toString() }.joinToString(",")

    fun Box<Int>.each(step: (Int) -> Int): String = "int:" + tag + ":" + step(content)

    @JvmName("eachText")
    fun Box<String>.each(step: (String) -> Int): String = "text:" + tag + ":" + step(content)
}
