package kettle.sample

sealed class Shape
class Circle(val radius: Int) : Shape()
internal data object Hidden : Shape()

object Shapes {
    fun circle(): Shape = Circle(2)
    fun hidden(): Shape = Hidden
}
