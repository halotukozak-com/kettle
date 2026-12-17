package kettle.sample

interface Face {
    val tag: String

    fun greet(): String = "kotlin"

    val Int.thrice: Int get() = this * 3

    fun callThrice(): Int = 1.thrice
}

abstract class Base : Face {
    abstract val size: Int
    val fixed: Int = 7

    open val Int.twice: Int get() = this * 2

    abstract fun read(): Int

    open fun add(a: Int = 1, b: Int = 2): Int = a + b

    fun summary(): String = "$tag ${greet()} $size $fixed ${read()} ${add()} ${1.twice} ${callThrice()}"
}
