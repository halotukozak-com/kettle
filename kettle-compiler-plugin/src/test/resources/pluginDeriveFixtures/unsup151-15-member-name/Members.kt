package kettle.sample

class Counter(private val base: Int) {
    fun `add one`(n: Int): Int = base + n + 1
}

object Registry {
    fun `list all`(): String = "all"
}

interface Named {
    fun `display name`(): String
}

class Person : Named {
    override fun `display name`(): String = "person"
}

abstract class Base {
    abstract fun `make value`(): Int

    fun `twice made`(): Int = `make value`() * 2
}

class Impl : Base() {
    override fun `make value`(): Int = 21
}
