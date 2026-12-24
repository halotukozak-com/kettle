package kettle.sample

@JvmInline
value class Tag(val raw: String)

open class Handler {
    open fun handle(tag: Tag): String = "base:" + tag.raw

    open fun fallback(): Tag = Tag("none")
}

interface Namer {
    fun name(tag: Tag): String

    fun prefixed(tag: Tag): String = "default:" + tag.raw
}

fun runHandler(h: Handler): String = h.handle(Tag("x")) + "," + h.fallback().raw

fun runNamer(n: Namer): String = n.name(Tag("y")) + "," + n.prefixed(Tag("z"))
