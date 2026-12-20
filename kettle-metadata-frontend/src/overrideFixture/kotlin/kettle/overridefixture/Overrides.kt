package kettle.overridefixture

abstract class FreshRoot {
    abstract val label: String

    open val note: String = "root"
}

abstract class StillAbstract : FreshRoot() {
    abstract override val label: String

    abstract val extra: String

    override val note: String = "still"
}

interface Labeled {
    val tagLine: String
}

abstract class FromInterface : Labeled {
    abstract override val tagLine: String
}

abstract class SizedList : AbstractList<String>() {
    abstract override val size: Int

    val own: String = "own"
}

abstract class SizedJavaCollection : java.util.AbstractCollection<String>() {
    abstract override val size: Int
}

abstract class EntriesMap : java.util.AbstractMap<String, String>() {
    abstract override val entries: MutableSet<MutableMap.MutableEntry<String, String>>
}

open class PrimitiveRoot {
    open val count: Int = 0
}

class PrimitiveOverride : PrimitiveRoot() {
    override val count: Int = 1
}
