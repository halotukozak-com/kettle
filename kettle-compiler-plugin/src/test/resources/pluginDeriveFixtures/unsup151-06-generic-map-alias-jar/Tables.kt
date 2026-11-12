package kettle.sample

typealias Table<K, V> = Map<K, List<V>>

fun <K, V> firstOf(table: Table<K, V>, key: K): V? = table[key]?.firstOrNull()
