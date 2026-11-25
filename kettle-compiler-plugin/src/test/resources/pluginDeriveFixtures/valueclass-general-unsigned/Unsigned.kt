package kettle.sample

fun bump(x: UInt): UInt = x + 1u

fun bump(x: Int): Int = x + 100

fun big(): UInt = UInt.MAX_VALUE

fun UInt.halved(): UInt = this / 2u

fun asLong(x: UInt): Long = x.toLong()
