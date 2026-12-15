package kettle.sample

class Box<T>(private val value: T?) {
    fun get(): T? = value
}

abstract class Base {
    abstract fun label(): String?
}

class Impl(private val text: String?) : Base() {
    override fun label(): String? = text
}

fun firstOrNull(words: List<String>): String? = words.firstOrNull()
