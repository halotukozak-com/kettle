package kettle.smoke.facade

import kettle.surface.Counter

fun addInts(a: Int, b: Int): Int = a + b

fun betaLong(n: Long): Long = n

fun needsCounter(c: Counter): Int = c.count

object FacadeTools {
    fun label(s: String): String = s
}
