package kettle.sample

fun f(x: Int, d: Int = 10, block: (Int) -> Int): Int = block(x) + d
