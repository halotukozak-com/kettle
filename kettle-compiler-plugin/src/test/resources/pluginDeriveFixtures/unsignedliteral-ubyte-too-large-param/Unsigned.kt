package kettle.sample

fun byteU(a: UByte): Int = a.toInt()

fun shortU(a: UShort): Int = a.toInt()

fun withDefault(a: UByte, b: UShort = 7u): Int = a.toInt() * 100000 + b.toInt()

fun varargU(vararg a: UByte): Int = a.size
