package kettle.sample

sealed interface Shape

data class Circle(val radius: Double) : Shape

data class Square(val side: Double) : Shape

class Describer {
    fun describe(s: Shape): String =
        when (s) {
            is Circle -> "circle:" + s.radius
            is Square -> "square:" + s.side
        }
}
