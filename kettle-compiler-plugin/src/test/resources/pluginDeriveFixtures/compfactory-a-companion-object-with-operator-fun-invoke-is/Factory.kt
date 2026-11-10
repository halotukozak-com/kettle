package kettle.sample

class Point(val x: Int, val y: Int) {
    companion object {
        operator fun invoke(x: Int, y: Int): Point = Point(x, y)
    }
}
