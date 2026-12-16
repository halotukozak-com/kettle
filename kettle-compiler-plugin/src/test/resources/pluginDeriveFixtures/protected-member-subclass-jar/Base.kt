package kettle.sample

abstract class Base(protected val seed: Int) {
    protected var counter: Int = 0

    protected open fun label(): String = "kotlin"

    protected abstract fun step(): Int

    protected fun twice(x: Int): Int = x * 2

    fun describe(): String = label() + ":" + step() + ":" + twice(seed)
}

class KotlinBase : Base(3) {
    override fun step(): Int = ++counter
}
