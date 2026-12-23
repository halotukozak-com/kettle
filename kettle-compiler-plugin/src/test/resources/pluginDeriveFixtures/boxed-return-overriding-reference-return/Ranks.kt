package kettle.sample

abstract class ColumnType<T> {
    open fun notNullValueToDB(value: T & Any): Any = value

    fun valueToDB(value: T?): Any? = value?.let(::notNullValueToDB)
}

open class RankColumnType<T : Comparable<T>> : ColumnType<T>() {
    override fun notNullValueToDB(value: T): Int = value.toString().length
}

class ExactRankColumnType<T : Comparable<T>> : RankColumnType<T>() {
    override fun notNullValueToDB(value: T): Int = value.toString().length + 1
}
