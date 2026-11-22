package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User

inline fun <reified T> typeOfOrNull(): KType? = try { typeOf<T>() } catch (_: Throwable) { null }
inline fun <reified T> b(): KType? = typeOfOrNull<T>()

fun ok(): Int = 1
inline fun <reified T> b2(): Int = java.lang.reflect.Array.getLength(arrayOfNulls<T>(1))
