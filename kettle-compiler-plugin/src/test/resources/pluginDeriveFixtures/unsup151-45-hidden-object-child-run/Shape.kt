package kettle.sample

sealed interface Shape
class Circle(val radius: Int) : Shape
internal object HiddenObject : Shape

object Shapes {
    fun circle(): Shape = Circle(2)
    fun hidden(): Shape = HiddenObject
}
