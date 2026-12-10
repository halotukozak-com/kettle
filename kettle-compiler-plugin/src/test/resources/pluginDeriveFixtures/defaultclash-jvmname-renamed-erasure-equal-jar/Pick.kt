package kettle.sample

class Box<T>(val value: T)

fun pick(box: Box<Int>): String = "int:${box.value}"

@JvmName("pickString")
fun pick(box: Box<String>, times: Int = 2): String = "string:${box.value.repeat(times)}"
