package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun show(b: Box<String>?): String = if (b == null) "none" else "some:" + b.v

fun showInt(b: Box<Int>?, n: Int): String = if (b == null) "none" else "some:" + (b.v + n)

class Holder {
    fun take(b: Box<String>?): String = if (b == null) "none" else "t:" + b.v
}
