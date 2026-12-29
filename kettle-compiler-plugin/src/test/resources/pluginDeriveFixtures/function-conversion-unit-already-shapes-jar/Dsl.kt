package kettle.sample

fun each(n: Int, d: Int = 1, block: (Int) -> Unit) {
    for (i in 1..n) block(i * d)
}

fun pair(a: Int, b: Int = 1, block: (Int, Int) -> Unit) = block(a, b)

fun thunk(n: Int = 1, block: () -> Unit) {
    repeat(n) { block() }
}
