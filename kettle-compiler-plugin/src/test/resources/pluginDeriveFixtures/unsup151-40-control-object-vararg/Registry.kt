package kettle.sample

object Registry {
    fun join(vararg parts: String): String = parts.joinToString("/")

    fun sum(vararg xs: Int): Int = xs.sum()
}
