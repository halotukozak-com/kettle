package kettle.sample

fun sumUL(vararg xs: ULong): ULong = xs.fold(0uL) { acc, x -> acc + x }
