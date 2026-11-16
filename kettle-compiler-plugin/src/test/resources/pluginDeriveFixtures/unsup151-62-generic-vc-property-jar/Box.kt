package kettle.sample

@JvmInline
value class Box<T>(val v: T)

@JvmInline
value class CBox<T : CharSequence>(val v: T)

val top: Box<Int> = Box(9)

class Holder {
    val prop: Box<String> = Box("p")
    val nested: Box<Box<String>> = Box(Box("q"))
}
