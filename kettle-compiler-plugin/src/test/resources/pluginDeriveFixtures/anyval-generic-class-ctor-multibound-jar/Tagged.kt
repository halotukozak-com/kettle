package kettle.anyvalgenmulti

@JvmInline
value class Id(val raw: Int)

class Tagged<T>(val value: T, val id: Id) where T : Comparable<T>, T : java.io.Serializable
