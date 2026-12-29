package kettle.sample

@JvmInline
value class Box<T>(val value: T)

class Ctx(val n: Int)

context(ctx: Ctx)
suspend fun Box<Int>.shift(p: Int, d: Int = 10, block: (Int) -> Int): Box<Int> =
    Box(block(value + p + d + ctx.n))
