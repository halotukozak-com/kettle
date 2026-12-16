package kettle.sample

open class Outer(val label: String) {
    open class Inner(protected val seed: Int) {
        protected var counter: Int = 0

        protected open fun tag(): String = "kotlin"

        protected fun twice(x: Int): Int = x * 2

        fun describe(): String = tag() + ":" + (++counter) + ":" + twice(seed)
    }
}
