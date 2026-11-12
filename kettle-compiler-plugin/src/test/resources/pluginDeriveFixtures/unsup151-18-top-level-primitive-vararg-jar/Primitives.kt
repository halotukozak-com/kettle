package kettle.sample

fun sumBytes(vararg data: Byte): Int = data.sumOf { it.toInt() }

fun sumShorts(vararg data: Short): Int = data.sumOf { it.toInt() }

fun sumChars(vararg data: Char): Int = data.sumOf { it.code }

fun sumInts(vararg xs: Int): Int = xs.sum()

fun sumLongs(vararg xs: Long): Long = xs.sum()

fun sumFloats(vararg xs: Float): Float = xs.sum()

fun sumDoubles(vararg xs: Double): Double = xs.sum()

fun countTrue(vararg flags: Boolean): Int = flags.count { it }

fun String.repeatTotal(vararg counts: Int): String = this + counts.sum()
