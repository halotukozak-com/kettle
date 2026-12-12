package kettle.sample

sealed class Shape {
    abstract fun area(): Int
}

class Square(val side: Int) : Shape() {
    override fun area(): Int = side * side
}

class Holder(val label: String) {
    class Circle(val radius: Int) : Shape() {
        override fun area(): Int = radius * radius * 3
    }

    object Single : Shape() {
        override fun area(): Int = 1
    }
}

fun circle(radius: Int): Shape = Holder.Circle(radius)

fun square(side: Int): Shape = Square(side)
