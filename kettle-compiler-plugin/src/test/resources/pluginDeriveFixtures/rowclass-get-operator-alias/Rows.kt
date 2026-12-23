package kettle.sample

class Table<ID : Any>(val name: String)

class Key<ID : Any>(val value: ID, val table: Table<ID>)

open class Row<ID : Any>(val key: Key<ID>)

abstract class RowClass<ID : Any, out T : Row<ID>>(val table: Table<ID>, private val create: (Key<ID>) -> T) {
    operator fun get(key: Key<ID>): T = create(key)

    operator fun get(id: ID): T = get(Key(id, table))
}

class User(key: Key<Int>) : Row<Int>(key)

object Users : RowClass<Int, User>(Table("users"), ::User)
