package kettle.sample

@JvmInline
value class Id(val raw: Int)

fun Id?.bump(p: Int): Id? = this?.let { Id(it.raw + p) }

fun Id?.orDefault(p: Int): Id = this ?: Id(p)

fun Id?.render(p: Int): String = "${this?.raw}:$p"
