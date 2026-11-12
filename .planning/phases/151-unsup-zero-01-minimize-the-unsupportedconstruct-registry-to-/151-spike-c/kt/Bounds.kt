package spike

class Paired<A, B : Comparable<A>>(val a: A, val b: B) {
    fun both(): String = a.toString() + b.toString()
}

class Ranked<T>(val t: T) where T : Comparable<T>, T : java.io.Serializable {
    fun one(): T = t
    fun cmp(o: T): Int = t.compareTo(o)
}

class RankedRev<T>(val t: T) where T : java.io.Serializable, T : Comparable<T> {
    fun one(): T = t
}

fun <T> pick(x: T, y: T): T where T : Comparable<T>, T : java.io.Serializable = if (x >= y) x else y
fun <T> pickRev(x: T, y: T): T where T : java.io.Serializable, T : Comparable<T> = if (x >= y) x else y
