package kettle.sample

inline fun <reified R : Any> Int.tag(value: Any): String = "${this + 1}:${value is R}"
