package kettle.jvmstatic

object Registry {
    @JvmStatic fun twice(n: Int): Int = n * 2
    @JvmStatic fun <T> first(items: List<T>): T = items.first()
    @JvmStatic fun greet(name: String = "world"): String = "hello " + name
    fun plain(n: Int): Int = n + 1
}

class Holder {
    companion object {
        @JvmStatic fun shared(n: Int): String = "companion" + n
    }
}
