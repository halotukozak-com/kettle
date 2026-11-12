package kettle.sample

@JvmInline
value class Meters(val value: Double)

class Foo(val v: String) {
    companion object {
        fun tag(): String = "t"
    }
}

fun Foo(m: Meters, n: Int = 1): Foo = Foo("${m.value}-$n")
