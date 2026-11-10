package kettle.sample

fun describe(width: Int, height: Int): String = "w=" + width + ",h=" + height

class Box(val width: Int, val height: Int) {
    fun area(): Int = width * height
    fun resize(newWidth: Int, newHeight: Int): Box = Box(newWidth, newHeight)
}

data class Point(val x: Int, val y: Int)
