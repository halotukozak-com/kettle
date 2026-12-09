package kettle.staticovl

object Registry {
    @JvmStatic
    @JvmOverloads
    fun <T : Any> find(key: String, fallback: T? = null, prefix: String = "k"): String = "$prefix:$key:$fallback"

    @JvmStatic
    fun label(name: String = "world", times: Int = 1): String = name.repeat(times)

    @JvmStatic
    fun pick(a: Int): Int = a

    @JvmStatic
    fun pick(a: Int, b: Int): Int = a + b

    val ok: String get() = "ok"
}

class Host {
    companion object {
        @JvmStatic
        @JvmOverloads
        fun make(n: Int, tag: String = "t"): String = tag + n
    }
}
