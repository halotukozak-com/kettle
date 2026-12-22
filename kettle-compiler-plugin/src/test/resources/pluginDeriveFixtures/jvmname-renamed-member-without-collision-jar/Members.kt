package kettle.sample

class Key<T : Comparable<T>>(val value: T)

class Gt(val text: String)

class ClassOps {
    @JvmName("lessKey")
    infix fun <T : Comparable<T>> Key<T>.less(other: T): Gt = Gt("key:${value}<$other")

    infix fun <T : Comparable<T>> List<T>.less(other: T): Gt = Gt("list:${size}<$other")
}
