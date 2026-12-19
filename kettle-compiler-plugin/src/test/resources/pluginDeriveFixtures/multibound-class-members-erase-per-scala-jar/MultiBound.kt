package kettle.sample

interface Named { fun name(): String }
interface Aged { fun age(): Int }

class Person(private val n: String, private val a: Int) : Named, Aged {
    override fun name(): String = n
    override fun age(): Int = a
}

class Pick<T>(val first: T, val second: T) where T : Named, T : Aged {
    fun total(): Int = first.age() + second.age()
    fun swap(other: T): T = if (other.age() > first.age()) other else first
}

class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
    fun beats(other: T): Boolean = value.compareTo(other) > 0
    fun held(): T = value
}
