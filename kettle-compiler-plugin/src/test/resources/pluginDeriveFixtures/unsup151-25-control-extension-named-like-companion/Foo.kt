package kettle.sample

class Foo(val v: String) {
    companion object
}

fun Int.Foo(): Foo = Foo(toString())
