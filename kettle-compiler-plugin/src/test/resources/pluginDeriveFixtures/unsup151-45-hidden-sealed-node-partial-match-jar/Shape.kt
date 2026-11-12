package kettle.sample

sealed interface Shape
class Circle(val radius: Int) : Shape
internal sealed class Mid : Shape
internal class SubA : Mid()
internal class SubB : Mid()

object Shapes {
    fun circle(): Shape = Circle(2)
    fun hidden(): Shape = SubB()
}
