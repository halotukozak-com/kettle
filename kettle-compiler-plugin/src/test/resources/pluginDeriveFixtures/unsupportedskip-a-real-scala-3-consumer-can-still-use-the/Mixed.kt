package kettle.sample

class Supported {
    fun twice(x: Int): Int = x * 2
}

class Unsupported {
    inline fun <reified T> nameOf(value: T): String = T::class.simpleName ?: "?"
}
