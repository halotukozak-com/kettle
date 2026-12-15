package kettle.sample

@JvmInline
value class Id(val raw: Int)

class Ctx(val n: Int)

class Host {
    context(ctx: Ctx)
    fun pick(x: Id?, d: Int = 10, vararg rest: Int, sink: MutableList<in Int>, src: MutableList<out Number>): Id? {
        sink.add(src[0].toInt() + d + rest.sum() + ctx.n)
        return x
    }
}
