package kettle.sample

fun applyTwice(x: Int, f: (Int) -> Int): Int = f(f(x))

fun mapAll(xs: List<Int>, f: (Int) -> Int): List<Int> = xs.map(f)

class Transformer {
    fun transform(x: Int, f: (Int) -> Int): Int = f(x)
}

fun makeAdder(n: Int): (Int) -> Int = { x -> x + n }
