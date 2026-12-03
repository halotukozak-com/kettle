package kettle.sample

interface Check {
    fun test(value: Any?): Boolean
}

abstract class TypeRef<A> : Check

inline fun <reified T> checker(): Check = object : TypeRef<T>() {
    override fun test(value: Any?): Boolean = value is T
}
