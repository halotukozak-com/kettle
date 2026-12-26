package kettle.sample

import kotlin.reflect.KClass
import kotlin.reflect.typeOf

class Box<E>(private val item: E) {
    fun show(prefix: String, other: Any?): String = "$prefix:$item:$other"

    inline fun <reified R> show(other: R): String = show((typeOf<R>().classifier as KClass<*>).simpleName!!, other)
}

fun kotlinDirect(): String = Box("e").show(1) + "|" + Box(2L).show("x")
