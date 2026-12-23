package kettle.sample

open class Column<T>(val name: String)

abstract class Expression<T>(val sql: String)

class Literal<T>(sql: String) : Expression<T>(sql)

open class Builder {
    val updates = mutableListOf<String>()

    open operator fun <S> set(column: Column<S>, value: S) {
        updates += "${column.name}=$value"
    }

    open operator fun <T, S : T?, E : Expression<S>> set(column: Column<T>, value: E) = update(column, value)

    open fun <T, S : T?> update(column: Column<T>, value: Expression<S>) {
        updates += "${column.name}=${value.sql}"
    }
}
