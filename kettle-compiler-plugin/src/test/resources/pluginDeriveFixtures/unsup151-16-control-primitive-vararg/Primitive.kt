package kettle.sample

fun sumInts(vararg xs: Int): Int = xs.sum()

fun joinNamed(vararg xs: String, flag: Boolean): String = xs.joinToString("|") + flag
