package kettle.sample

class Box(val value: Int)

object BoxExt {
    fun Box.describe(): Int = value
}
