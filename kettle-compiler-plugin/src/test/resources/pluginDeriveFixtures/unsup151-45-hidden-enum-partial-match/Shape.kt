package kettle.sample

sealed interface Shape
class Circle(val radius: Int) : Shape
internal enum class Mode : Shape { A, B }

object Shapes {
    fun circle(): Shape = Circle(2)
    fun hidden(): Shape = Mode.B
}
