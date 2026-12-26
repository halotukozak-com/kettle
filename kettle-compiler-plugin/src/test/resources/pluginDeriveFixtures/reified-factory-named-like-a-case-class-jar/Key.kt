package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class Info(val kotlinType: KType)

data class Key<T : Any>(val name: String, val info: Info)

inline fun <reified T> infoOf(): Info = Info(typeOf<T>())

inline fun <reified T : Any> Key(name: String): Key<T> = Key(name, infoOf<T>())
