package kettle.sample

open class Column<T>(val name: String)

class EntityID<T : Any>(val value: T)

class CompositeId {
    val values = mutableListOf<String>()

    @JvmName("setWithEntityIdValue")
    operator fun <T : Any, ID : EntityID<T>> set(column: Column<ID>, value: T) {
        values += "${column.name}=v$value"
    }

    @JvmName("setWithNullableEntityIdValue")
    operator fun <T : Any, ID : EntityID<T>?> set(column: Column<ID>, value: T?) {
        values += "${column.name}=n$value"
    }

    @JvmName("setWithEntityID")
    operator fun <T : Any, ID : EntityID<T>> set(column: Column<ID>, value: ID) {
        values += "${column.name}=e${value.value}"
    }
}
