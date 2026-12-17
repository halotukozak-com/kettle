package kettle.sample

open class Base {
    val Int.twice: Int get() = this * 2

    fun callTwice(): Int = 1.twice
}
