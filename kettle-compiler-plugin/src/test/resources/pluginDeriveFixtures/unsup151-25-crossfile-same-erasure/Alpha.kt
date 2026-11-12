package kettle.sample

class Box<T>(val v: T)

fun pick(b: Box<String>): String = "s" + b.v
