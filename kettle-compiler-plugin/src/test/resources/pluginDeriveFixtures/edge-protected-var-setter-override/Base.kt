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

abstract class Named {
    abstract var label: String
    abstract var isOpen: Boolean

    fun describe(): String = "$label:$isOpen"
}

class KotlinNamed : Named() {
    override var label: String = "kotlin"
    override var isOpen: Boolean = false
}
