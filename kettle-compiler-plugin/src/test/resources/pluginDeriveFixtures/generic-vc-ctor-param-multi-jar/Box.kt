package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun <T> box(t: T): Box<T> = Box(t)

class Both(val a: Box<String>, val tag: String, val b: Box<Int>) {
    fun describe(): String = "${a.v}/$tag/${b.v}"
}

open class Base(val b: Box<String>) {
    fun baseDescribe(): String = "base:${b.v}"
}

class Derived(b: Box<String>, val extra: Int) : Base(b) {
    fun derivedDescribe(): String = "${baseDescribe()}+$extra"
}
