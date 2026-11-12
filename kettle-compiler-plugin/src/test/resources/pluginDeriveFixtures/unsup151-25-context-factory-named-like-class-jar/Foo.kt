package kettle.sample

class Foo(val v: String) {
    companion object
}

context(prefix: String)
fun Foo(x: Int): Foo = Foo(prefix + x)
