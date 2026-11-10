package kettle.sample

@JvmInline value class Name(val s: String)

fun greet(n: Name): Name = Name("hi " + n.s)
fun label(n: Name): String = n.s
