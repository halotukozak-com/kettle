package kettle.sample

@JvmInline value class Tag(val s: String)

class Doc(val title: String)

fun defaultTag(): Tag = Tag("base")

fun shout(t: Tag): Tag = Tag(t.s.uppercase())

fun text(t: Tag): String = t.s

fun describe(t: Tag): String = "tag:" + t.s

fun describe(s: String): String = "string:" + s

fun Tag.suffixed(n: Int): Tag = Tag(s + n)

operator fun Doc.plus(t: Tag): Doc = Doc(title + "#" + t.s)

operator fun Doc.plus(s: String): Doc = Doc(title + "+" + s)
