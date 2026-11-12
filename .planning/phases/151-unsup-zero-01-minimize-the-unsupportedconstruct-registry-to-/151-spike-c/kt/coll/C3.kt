package coll3

class Foo(val n: Int) {
    companion object {
        fun make(): Foo = Foo(0)
    }
}

fun Foo(s: String): Foo = Foo(s.length)
fun Int.Foo(): Foo = Foo(this)
