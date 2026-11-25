package kettle.sample

fun <T> countArrays(vararg values: Array<T>): Int = values.sumOf { it.size }

fun joinRows(vararg rows: Array<String>): String = rows.joinToString("/") { it.joinToString("") }

fun sumRows(vararg rows: IntArray): Int = rows.sumOf { it.sum() }

fun depth(vararg grids: Array<IntArray>): Int = grids.sumOf { grid -> grid.sumOf { it.size } }

object Matrix {
    fun width(vararg rows: Array<String>): Int = rows.maxOf { it.size }

    fun <T> firstCells(vararg rows: Array<T>): String = rows.joinToString("") { it[0].toString() }
}

class Grid(vararg val rows: IntArray) {
    fun total(): Int = rows.sumOf { it.sum() }

    fun plus(vararg extra: Array<String>): String = "${total()}+${extra.sumOf { it.size }}"

    companion object {
        fun cells(vararg rows: LongArray): Long = rows.sumOf { it.sum() }
    }
}

fun kotlinDirect(): String {
    val ab = arrayOf("a", "b")
    val c = arrayOf("c")
    return listOf(
        countArrays(ab, c),
        countArrays<String>(),
        joinRows(ab, c),
        sumRows(intArrayOf(1, 2), intArrayOf(3)),
        depth(arrayOf(intArrayOf(1, 2)), arrayOf(intArrayOf(3), intArrayOf())),
        Matrix.width(ab, c),
        Matrix.firstCells(ab, c),
        Grid(intArrayOf(1, 2), intArrayOf(4)).total(),
        Grid(intArrayOf(5)).plus(ab, c),
        Grid.cells(longArrayOf(1L, 2L), longArrayOf(3L)),
    ).joinToString(",")
}
