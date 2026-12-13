package kettle.sample

class Base(val value: Int)

class Suffix(val value: String)

context(base: Base)
fun plusDefault(x: Int, d: Int = 10): Int = base.value + x + d

context(base: Base, suffix: Suffix)
fun join(a: String, b: String = "b", c: String = "c"): String = a + b + c + base.value + suffix.value

context(base: Base)
fun String.tagged(x: Int, d: Int = 10): String = this + ":" + (base.value + x + d)

class Host {
    context(base: Base)
    fun member(d: Int = 10): Int = base.value + d
}

object Registry {
    context(base: Base)
    fun lookup(key: String, fallback: String = "none"): String = key + "=" + fallback + base.value
}
