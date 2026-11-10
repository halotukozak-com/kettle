package kettle.sample

interface Named { fun name(): String }
interface Aged { fun age(): Int }
open class Animal(val tag: String)

class Person(private val n: String, private val a: Int) : Named, Aged {
    override fun name(): String = n
    override fun age(): Int = a
}

class Dog(tag: String, private val a: Int) : Animal(tag), Aged { override fun age(): Int = a }

class Pick<T>(val first: T, val second: T) where T : Named, T : Aged {
    fun total(): Int = first.age() + second.age()
    fun label(): String = first.name() + "+" + second.name()
}

object PickFactory { fun make(): Pick<Person> = Pick(Person("ann", 3), Person("bob", 4)) }
object Describe { fun <T> describe(t: T): String where T : Aged, T : Named = t.name() + ":" + t.age() }
object DescribeReversed { fun <T> describe(t: T): String where T : Named, T : Aged = t.name() + ":" + t.age() }
object MixedPick { fun <T> pick(t: T): String where T : Aged, T : Animal = t.tag + ":" + t.age() }
