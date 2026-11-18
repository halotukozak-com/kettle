package kettle.smoke.linkage

fun viaHelper(n: Int): Int = Helper.twiceIt(n)

object Helper {
    fun twiceIt(n: Int): Int = n * 2
}
