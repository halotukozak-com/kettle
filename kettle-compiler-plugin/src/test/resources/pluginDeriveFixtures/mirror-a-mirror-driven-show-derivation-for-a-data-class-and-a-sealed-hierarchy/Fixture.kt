package kettle.sample

data class Point(val x: Int, val y: Int)

sealed interface Shape
data class Circle(val radius: Double) : Shape
data class Square(val side: Double) : Shape
