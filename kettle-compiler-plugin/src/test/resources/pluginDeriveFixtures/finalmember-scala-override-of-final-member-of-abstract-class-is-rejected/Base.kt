package kettle.sample

abstract class Base {
    abstract val name: String
    val size: Int = 1

    fun readSize(): Int = size
}
