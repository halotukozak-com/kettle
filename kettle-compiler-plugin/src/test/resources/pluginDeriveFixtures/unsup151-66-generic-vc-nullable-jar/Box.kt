package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun maybe(s: String): Box<String>? = if (s.isEmpty()) null else Box(s)

fun maybeInt(n: Int): Box<Int>? = if (n < 0) null else Box(n)

fun Box<String>?.label(): String = if (this == null) "none" else "some:" + v

val topMaybe: Box<Int>? = Box(9)

val topNone: Box<Int>? = null

class Holder {
    val prop: Box<String>? = Box("p")
    val none: Box<String>? = null

    fun give(s: String): Box<String>? = maybe(s)
}
