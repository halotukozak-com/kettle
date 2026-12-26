package kettle.sample

import kotlin.reflect.typeOf

interface Check {
    fun test(value: Any?): Boolean
}

inline fun <reified T> nameOf(): Check = object : Check {
    override fun test(value: Any?): Boolean = value is T && typeOf<T>().isMarkedNullable
}
