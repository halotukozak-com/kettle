package kettle.sample

enum class Flagged {
    ON {
        override fun f(): Int = 1
    },
    OFF;

    open fun f(): Int = 0

    inline fun <reified T> kind(value: T): String = T::class.simpleName ?: "?"
}
