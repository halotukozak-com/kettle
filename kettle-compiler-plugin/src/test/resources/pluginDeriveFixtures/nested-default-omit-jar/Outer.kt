package kettle.sample

class Outer<T> {
    class Nest<U>(val u: U) {
        fun show(x: Int = 1): String = "$u:$x"
    }
}
