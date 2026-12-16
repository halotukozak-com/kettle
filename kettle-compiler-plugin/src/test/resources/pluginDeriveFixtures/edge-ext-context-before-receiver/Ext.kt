package kettle.sample

class Logger(val prefix: String)

context(l: Logger)
inline fun <reified R : Any> Int.tag(value: Any): String = l.prefix + (this + 1) + ":" + (value is R)
