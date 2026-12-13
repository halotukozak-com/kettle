package kettle.sample

fun scaled(x: Int, d: Int = 10, block: (Int) -> Int): Int = block(x) + d
