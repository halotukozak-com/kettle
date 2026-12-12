package kettle.sample

open class Column<T>(val label: String)

class IntColumn : Column<Int>("points")

infix fun <T : Comparable<T>, S : T?> Column<in S>.greater(other: T): String = "$label>$other"
