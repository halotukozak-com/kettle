package kettle.sample

class Labeled(val tag: String, val count: Int) {
    constructor(tag: String, count: Int = 7, extra: Boolean) : this(tag, if (extra) count + 1 else count)

    fun render(): String = tag + ":" + count
}
