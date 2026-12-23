package kettle.sample

import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.typeOf

class Info(val type: KClass<*>, val kotlinType: KType?) {
    companion object {
        val none: Info = Info(Any::class, null)
    }
}

inline fun <reified T> info(): Info = Info(T::class, typeOf<T>())

data class Key<T : Any> @JvmOverloads constructor(val name: String, private val type: Info = info<Any>()) {
    fun describe(): String = "$name:${type.type.simpleName}"
}

@JvmSynthetic
inline fun <reified T : Any> Key(name: String): Key<T> = Key(name, info<T>())
