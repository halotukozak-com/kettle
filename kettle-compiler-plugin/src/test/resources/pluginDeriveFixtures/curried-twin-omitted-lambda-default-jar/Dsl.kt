package kettle.sample

fun f(x: Int, d: Int = 10, block: (Int) -> Int): Int = block(x) + d

fun g(x: Int, d: Int = 10, block: (Int, Int) -> Int): Int = block(x, d)

fun apply2(x: Int, block: (Int) -> Int): Int = block(x)

fun twice(): (Int) -> Int = { it * 2 }

fun w5(x: Int, d: Int = 10, block: (Int, Int, Int, Int, Int) -> Int): Int = block(x, d, 1, 2, 3)

fun w22(x: Int, d: Int = 10, block: (Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Int): Int = block(x, d, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1)
