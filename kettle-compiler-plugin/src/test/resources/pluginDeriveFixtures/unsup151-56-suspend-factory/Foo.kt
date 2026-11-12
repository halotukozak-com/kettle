package kettle.sample

class Foo(val v: String) {
    companion object {
        fun tag(): String = "t"
    }
}

suspend fun Foo(x: Int): Foo = Foo("s$x")
