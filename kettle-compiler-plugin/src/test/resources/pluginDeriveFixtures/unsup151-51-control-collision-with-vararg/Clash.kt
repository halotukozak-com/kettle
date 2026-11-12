package kettle.sample

class ClashVar {
    fun `a b`(vararg xs: Int): Int = xs.size

    fun `a$u0020b`(vararg ys: Int): Int = ys.size + 10

    fun plain(): Int = 3
}
