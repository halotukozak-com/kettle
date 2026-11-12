package kettle.sample

data class Point(val x: Int, val y: Int) {
    companion object {
        fun apply(): Point = Point(0, 0)
    }
}
