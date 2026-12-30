package kettle.sample

sealed interface Shape {
    data class Rect(val w: Int, val h: Int) : Shape
}
