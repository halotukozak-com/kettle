package kettle.sample

fun sumU(vararg xs: UInt): UInt = xs.fold(0u) { acc, x -> acc + x }
fun countU(prefix: String, vararg xs: UInt): String = prefix + xs.size
