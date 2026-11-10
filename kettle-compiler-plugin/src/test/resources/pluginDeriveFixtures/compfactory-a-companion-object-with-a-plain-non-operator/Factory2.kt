package kettle.sample2

class Point3(val x: Int, val y: Int) {
    companion object {
        fun create(x: Int, y: Int): Point3 = Point3(x, y)
    }
}
