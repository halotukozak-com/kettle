package kettle.sample

class Outer {
    object Registry {
        val n: Int = 7

        inline fun <reified T> kind(value: T): String = T::class.simpleName ?: "?"
    }
}
