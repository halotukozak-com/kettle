package kettle.sample

@JvmInline
value class Box<T>(val v: T)

@JvmInline
value class CBox<T : CharSequence>(val v: T)

fun make(s: String): Box<String> = Box(s)

fun makeInt(n: Int): Box<Int> = Box(n)

fun makeNested(s: String): Box<Box<String>> = Box(Box(s))

fun makeBounded(s: String): CBox<String> = CBox(s)

class Holder {
    fun give(s: String): Box<String> = Box(s)
}
