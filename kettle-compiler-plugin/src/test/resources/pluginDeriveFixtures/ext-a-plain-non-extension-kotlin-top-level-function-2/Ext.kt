package kettle.sample

class Box(val value: Int)

fun Box.double(): Int = value * 2
fun Box.plus(n: Int): Int = value + n
fun plainDouble(b: Box): Int = b.value * 2
