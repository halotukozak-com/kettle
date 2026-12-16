package kettle.sample

abstract class Base {
    protected abstract var level: Int

    fun bump(): Int {
        level += 1
        return level
    }
}

class KotlinBase : Base() {
    override var level: Int = 1
}
