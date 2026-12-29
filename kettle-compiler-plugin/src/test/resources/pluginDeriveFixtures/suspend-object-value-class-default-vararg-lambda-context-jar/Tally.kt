package kettle.sample

@JvmInline
value class Id(val raw: Int)

class Ctx(val n: Int)

object Tally {
    context(ctx: Ctx)
    suspend fun total(x: Id, d: Int = 10, vararg rest: Int, block: (Int) -> Int): Id =
        Id(block(x.raw + d + rest.sum() + ctx.n))
}
