package kettle.sample

class Base(val value: Int)

class Suffix(val value: String)

class Box<T>(val content: T)

context(base: Base)
fun plusDefault(x: Int, d: Int = 10): Int = base.value + x + d

context(base: Base)
fun middle(a: Int, b: Int = 20, c: Int): String = "$a,$b,$c,${base.value}"

context(base: Base)
fun allDefaulted(a: Int = 1, b: Int = 2): Int = base.value + a * 10 + b

context(base: Base, suffix: Suffix)
fun join(a: String, b: String = "b", c: String = "c"): String = a + b + c + base.value + suffix.value

context(base: Base)
fun String.tagged(x: Int, d: Int = 10): String = this + ":" + (base.value + x + d)

context(prefix: String)
fun greet(name: String, mark: String = "?"): String = "$prefix:$name$mark"

context(first: String)
fun echo(second: String = "s"): String = "$first/$second"

context(base: Base, seed: Long)
fun wide(x: Long, y: Int = 7, z: Long = 100L): String = "$x,$y,$z,$seed,${base.value}"

context(base: Base)
fun total(label: String = "t", vararg xs: Int): String = "$label:${xs.sum()}:${base.value}"

context(base: Base)
fun describe(box: Box<String>, d: Int = 2): String = "str:${box.content}:$d:${base.value}"

@JvmName("describeInts")
context(base: Base)
fun describe(box: Box<Int>, d: Int = 1): String = "int:${box.content}:$d:${base.value}"

@JvmName("renamedSum")
context(base: Base)
fun sum(a: Int, b: Int = 4): Int = base.value + a + b

context(base: Base)
suspend fun fetch(x: Int, d: Int = 10): Int = base.value + x + d

context(base: Base)
inline fun <reified T> named(x: Int, d: Int = 2): String = T::class.simpleName + ":" + (base.value + x + d)

data class Point(val x: Int) {
    companion object {
        context(base: Base)
        fun origin(d: Int = 1): Int = base.value + d
    }
}

object Statics {
    @JvmStatic
    context(base: Base)
    fun stat(x: Int = 4): Int = base.value + x

    @JvmStatic
    context(base: Base)
    operator fun invoke(d: Int = 6): Int = base.value + d

    object Inner {
        context(base: Base)
        fun deep(x: Int = 1): Int = base.value + x
    }
}

class Host {
    context(base: Base)
    fun member(d: Int = 10): Int = base.value + d
}

object Registry {
    context(base: Base)
    fun lookup(key: String, fallback: String = "none"): String = key + "=" + fallback + base.value
}

object Adder {
    context(base: Base)
    operator fun invoke(x: Int, d: Int = 10): Int = base.value + x + d
}

class Maker {
    companion object {
        context(base: Base)
        fun make(x: Int, d: Int = 3): Int = base.value + x + d
    }
}

context(base: Base)
fun duo(x: Int, d: Int = 2): Int = base.value + x + d

context(base: Base)
fun duo(label: String): String = label + base.value

class Members {
    context(prefix: String)
    fun label(name: String, mark: String = "?"): String = "$prefix:$name$mark"

    context(base: Base)
    suspend fun later(x: Int, d: Int = 10): Int = base.value + x + d

    @JvmName("memberRenamed")
    context(base: Base)
    fun renamed(a: Int, b: Int = 4): Int = base.value + a + b

    context(base: Base)
    operator fun invoke(x: Int, d: Int = 10): Int = base.value + x + d

    context(base: Base)
    inline fun <reified T> named(x: Int, d: Int = 2): String = T::class.simpleName + ":" + (base.value + x + d)
}

data class Money(val cents: Int) {
    context(base: Base)
    fun bump(extra: Int = 1): Int = base.value + cents + extra
}

class Holder<T>(val item: T) {
    context(base: Base)
    fun held(extra: T, separator: String = "/"): String = "$item$separator$extra:${base.value}"
}

class Bounded<T : Number>(val item: T) {
    context(base: Base)
    fun add(x: T, d: Int = 1): Int = base.value + item.toInt() + x.toInt() + d
}

class Duo {
    context(base: Base)
    fun pick(x: Int, d: Int = 2): Int = base.value + x + d

    context(base: Base)
    fun pick(label: String): String = label + base.value
}

open class Open {
    context(base: Base)
    open fun opened(d: Int = 1): Int = base.value + d
}

open class Partly {
    context(base: Base)
    fun pick(x: Int, d: Int = 2): Int = base.value + x + d

    context(base: Base)
    open fun pick(label: String): String = label + base.value
}

object Variadic {
    context(base: Base)
    fun pick(tag: String = "t", vararg xs: Int): String = "$tag:${xs.sum()}:${base.value}"

    context(base: Base)
    fun pick(tag: String = "t", vararg xs: Boolean): String = "$tag:${xs.count { it }}:${base.value}"
}

enum class Shade {
    DARK;

    companion object {
        context(base: Base)
        fun tint(d: Int = 1): Int = base.value + d
    }
}

class Multi {
    context(base: Base)
    fun <T> size(value: T, d: Int = 1): Int where T : java.io.Serializable, T : CharSequence = base.value + value.length + d
}
