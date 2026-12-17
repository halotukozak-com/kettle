package kettle.sample

fun ints(): UIntArray = uintArrayOf(5u, 3u, 4u, 1u)
fun longs(): ULongArray = ulongArrayOf(5uL, 3uL, 4uL, 1uL)
fun blank(): UIntArray = UIntArray(6)
fun bytes(): List<UByte> = listOf(200u, 100u)
fun shorts(): Sequence<UShort> = sequenceOf(40000u, 30000u)
fun words(): List<String> = listOf("a", "bb", "ccc")

fun three(): UInt = 3u
fun nine(): UInt = 9u
fun threeLong(): ULong = 3uL
fun length(s: String): UInt = s.length.toUInt()

fun render(a: UIntArray): String = a.joinToString(",")
fun renderLongs(a: ULongArray): String = a.joinToString(",")
