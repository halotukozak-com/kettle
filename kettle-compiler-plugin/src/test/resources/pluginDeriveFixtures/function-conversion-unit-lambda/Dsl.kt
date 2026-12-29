package kettle.sample

fun each(n: Int, d: Int = 1, block: (Int) -> Unit) {
    for (i in 1..n) block(i * d)
}

fun once(block: () -> Unit) = block()

fun eachNamed(n: Int, block: (Int) -> Unit) = each(n, block = block)

fun pair(a: Int, b: Int = 1, block: (Int, Int) -> Unit) = block(a, b)
