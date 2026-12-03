package kettle.sample

typealias Props<K, V> = java.util.HashMap<K, V>

fun propCount(p: Props<*, *>): Int = p.size

fun propKeys(p: Props<String, *>): Int = p.keys.size
