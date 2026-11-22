package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User

inline fun <reified T> a(): KType = typeOf<T>()
inline fun <reified T> a2(): KType = typeOf<List<T>>()
inline fun <reified T> a3(): KType? = try { typeOf<T>() } catch (_: Throwable) { null }

fun ok(): Int = 1
