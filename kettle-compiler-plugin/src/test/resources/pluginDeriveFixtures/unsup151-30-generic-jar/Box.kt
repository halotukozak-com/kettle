package kettle.sample

@JvmInline
value class Box<T>(val v: T)

class Holder {
    fun boxes(): List<Box<String>> = listOf(Box("a"), Box("b"))

    fun nested(): List<Box<Box<Int>>> = listOf(Box(Box(7)))
}
