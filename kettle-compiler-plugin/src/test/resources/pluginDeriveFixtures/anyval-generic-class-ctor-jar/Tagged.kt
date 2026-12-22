package kettle.anyvalgenctor

@JvmInline
value class Id(val raw: Int)

class Tagged<T : Comparable<T>>(val value: T, val id: Id)
