package kettle.sample

class Ctx(val n: Int)

class Members(val base: Int) {
    constructor(label: String, scale: Int = 1, vararg more: Int) : this(label.length * scale + more.sum())

    fun scaled(x: String, d: Int = 10, vararg rest: Int): String = "$x:$d:${rest.joinToString()}"

    fun labelled(x: String, tag: String = "t", vararg rest: Int): String = "$x:$tag:${rest.joinToString()}"

    context(ctx: Ctx)
    suspend fun later(x: String?, d: Int = 5, vararg rest: Int): String = "$x:$d:${rest.joinToString()}:${ctx.n}"
}
