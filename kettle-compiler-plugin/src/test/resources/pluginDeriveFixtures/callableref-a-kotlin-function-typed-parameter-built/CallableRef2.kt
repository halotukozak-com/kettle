package kettle.sample2

fun square(x: Int): Int = x * x
val squareRef: (Int) -> Int = ::square
fun applyRef(x: Int): Int = squareRef(x)
