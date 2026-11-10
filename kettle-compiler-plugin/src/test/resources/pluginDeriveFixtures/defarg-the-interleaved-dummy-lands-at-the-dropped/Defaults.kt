package kettle.sample

fun greet(name: String, greeting: String = "hello"): String = greeting + ", " + name

fun sum3(a: Int, b: Int = 10, c: Int = 100): Int = a + b + c

class Box(val width: Int, val height: Int) {
    fun resize(newWidth: Int, newHeight: Int = 5): Int = newWidth + newHeight
}

fun middleDefault(a: Int, b: Int = 1, c: Int): Int = a + b + c

fun tag(prefix: String, sep: String = "-", suffix: String): String = prefix + sep + suffix
