package kettle.sample

class Foo(val v: String) {
    companion object {
        fun apply(x: Int): Foo = Foo("c$x")
    }
}

fun Foo(x: Int): Foo = Foo("t$x")
