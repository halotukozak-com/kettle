package kettle.sample

@JvmInline
value class Box<T>(val v: T)

class Holder(val box: Box<String>, val n: Int) {
    constructor(label: String, a: Int) : this(Box(label), a)

    fun show(): String = box.v + ":" + n
}
