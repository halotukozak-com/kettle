package kettle.sample

abstract class Base {
    protected open var level: Int = 1

    fun bump(): Int {
        level += 1
        return level
    }
}
