package kettle.sample

class Tagged(val tag: String) {
    constructor(tag: String, n: Int) : this(tag + n)

    fun render(): String = tag
}
