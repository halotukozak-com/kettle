package kettle.sample

fun square(x: Int): Int = x * x

fun applyFn(x: Int, f: (Int) -> Int): Int = f(x)

class Doubler {
    fun double(x: Int): Int = x * 2
}
