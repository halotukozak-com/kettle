package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

data class Key<T : Any>(val name: String, val type: KType)

inline fun <reified T : Any> Key(name: String): Key<T> = Key(name, typeOf<T>())
