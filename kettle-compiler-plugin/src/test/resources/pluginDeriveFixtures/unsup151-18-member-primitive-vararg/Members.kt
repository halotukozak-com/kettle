package kettle.sample

object Bytes {
    fun of(vararg data: Byte): Int = data.sumOf { it.toInt() }
}

class Holder(val tag: String) {
    fun total(vararg xs: Int): String = tag + xs.sum()

    fun totalThen(vararg xs: Long, extra: Long): Long = xs.sum() + extra

    companion object {
        @JvmStatic
        fun of(vararg data: Byte): Int = data.sumOf { it.toInt() } * 10
    }
}
