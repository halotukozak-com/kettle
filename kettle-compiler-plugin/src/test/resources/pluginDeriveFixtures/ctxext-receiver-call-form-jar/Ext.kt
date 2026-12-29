package kettle.sample

class Logger(val prefix: String)

context(l: Logger)
inline fun <reified R : Any> Int.tag(value: Any): String = l.prefix + (this + 1) + ":" + (value is R)

context(l: Logger)
fun <R> Int.convert(value: R): String = l.prefix + this + ":" + value

context(l: Logger)
fun Int.plain(n: Int): String = l.prefix + this + "/" + n
