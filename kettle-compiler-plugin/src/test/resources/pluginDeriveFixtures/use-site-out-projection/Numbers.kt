package kettle.sample

class Cell<T>(var value: T)

fun total(src: MutableList<out Number>): Int = src.sumOf { it.toInt() }

fun <T : Any> copyInto(src: Cell<out T>, dst: Cell<in T>): String {
    dst.value = src.value
    return dst.value.toString()
}

fun numbers(): MutableList<out Number> = mutableListOf(4, 5)

class Sink {
    fun count(cells: Cell<out CharSequence>): Int = cells.value.length
}
