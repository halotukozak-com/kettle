package kettle.sample.boxes

class Box(@JvmField val item: Any?)

inline fun <reified T> holds(box: Box): Boolean = box.item is T

fun greet(name: String): String = "hello " + name
