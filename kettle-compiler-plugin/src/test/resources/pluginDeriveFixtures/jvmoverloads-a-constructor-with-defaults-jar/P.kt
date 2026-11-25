package kettle.overloads2

class P @JvmOverloads constructor(val a: Int, val b: Int = 1, val c: Int = 2) {
    @JvmOverloads
    fun sum(extra: Int = 0, more: Int = 0): Int = a + b + c + extra + more
}
