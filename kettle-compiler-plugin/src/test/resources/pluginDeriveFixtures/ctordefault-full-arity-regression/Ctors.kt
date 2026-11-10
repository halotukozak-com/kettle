package kettle.sample

class Sized(val w: Int, val h: Int = 5) {
    fun area(): Int = w * h
}

class Middle(val a: Int, val b: Int = 1, val c: Int) {
    fun total(): Int = a + b + c
}

data class Point(val x: Int, val y: Int = 2)

class Sibling(val tag: String) {
    fun read(): String = "sibling:" + tag
}
