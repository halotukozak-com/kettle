package kettle.sample

interface Shape {
    fun area(scale: Int = 1): Int
    val label: String get() = "shape"
}

@JvmInline
value class Sq(val side: Int) : Shape {
    override fun area(scale: Int): Int = side * side * scale
}
