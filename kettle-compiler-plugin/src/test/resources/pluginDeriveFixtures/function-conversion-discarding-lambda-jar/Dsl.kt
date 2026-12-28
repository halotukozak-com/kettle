package kettle.sample

fun each(n: Int, d: Int = 1, block: (Int) -> Unit) {
    for (i in 1..n) block(i * d)
}

fun keep(n: Int, d: Int = 1, block: (Int) -> Any): Int = (1..n).sumOf { block(it * d).toString().length }
