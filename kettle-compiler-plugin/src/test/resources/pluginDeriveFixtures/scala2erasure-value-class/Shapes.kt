package kettle.sample

@JvmInline
value class Id(val raw: Int)

class Tagged<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
    fun idPlus(base: Id, other: Id): Int = base.raw + other.raw

    fun next(id: Id): Id = Id(id.raw + 1)

    fun above(other: T): Boolean = value.compareTo(other) > 0
}
