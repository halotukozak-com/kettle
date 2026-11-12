sealed interface Shape
class Circle(val radius: Int) : Shape
data class Pt(val x: Int, val y: Int)
enum class Color { RED, GREEN }

object Shapes {
    fun circle(): Shape = Circle(2)
    fun color(): Color = Color.GREEN
}
