package kettle.sample

@JvmInline
value class Id(val raw: Int)

class Ctx(val n: Int)

class Members {
    fun plain(x: Int, vararg rest: Int): String = "$x:${rest.joinToString()}"

    context(ctx: Ctx)
    fun withContext(x: Id, vararg rest: Int): String = "${x.raw}:${rest.joinToString()}:${ctx.n}"

    context(ctx: Ctx)
    suspend fun later(x: String?, vararg rest: Int): String = "$x:${rest.joinToString()}:${ctx.n}"
}
