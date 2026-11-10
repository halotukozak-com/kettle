package kettle.sample

fun uintLess(a: UInt, b: UInt): Boolean = a < b
fun uintCompare(a: UInt, b: UInt): Int = a.compareTo(b)
fun uintDiv(a: UInt, b: UInt): UInt = a / b
fun uintRem(a: UInt, b: UInt): UInt = a % b
fun uintPlus(a: UInt, b: UInt): UInt = a + b
fun uintMinus(a: UInt, b: UInt): UInt = a - b

fun ulongLess(a: ULong, b: ULong): Boolean = a < b
fun ulongCompare(a: ULong, b: ULong): Int = a.compareTo(b)
fun ulongDiv(a: ULong, b: ULong): ULong = a / b

fun ubyteLess(a: UByte, b: UByte): Boolean = a < b
fun ushortLess(a: UShort, b: UShort): Boolean = a < b
