package kettle.sample

class Tagged<A, B>(val first: A, val second: B)

fun keysRo(m: Map<String, *>): Int = m.size

fun keysMutable(m: MutableMap<String, *>): Int = m.size

fun leading(m: MutableMap<*, String>): Int = m.size

fun nested(rows: List<Map<String, *>>): Int = rows.sumOf { it.size }

fun lookup(m: Map<String, Int>): Map<String, *> = m

fun pairFirst(p: Pair<String, *>): String = p.first

fun entryKey(e: Map.Entry<String, *>): String = e.key

fun taggedFirst(t: Tagged<String, *>): String = t.first

typealias Props<K, V> = java.util.HashMap<K, V>

fun propCount(p: Props<String, *>): Int = p.size
