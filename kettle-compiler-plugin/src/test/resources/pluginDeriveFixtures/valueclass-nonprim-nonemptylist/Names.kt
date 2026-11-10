package kettle.sample

@JvmInline value class Names(val all: List<String>)

fun namesFirst(n: Names): String = n.all.first()
fun sanityNp(x: Int): Int = x
