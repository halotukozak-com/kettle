package kettle.sample

class Folded(val a: Int) {
    constructor(a: Int, b: Int = 0) : this(a + b)

    fun render(): String = a.toString()
}
