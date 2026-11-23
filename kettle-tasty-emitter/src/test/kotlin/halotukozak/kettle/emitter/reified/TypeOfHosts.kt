@file:JvmName("TypeOfHosts")

package halotukozak.kettle.emitter.reified

import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * Real kotlinc output for `inline fun <reified T>` hosts: the compiled fallback bodies of these functions are what
 * the rewriter turns into KType-taking variants, so the tests read this class's own bytes.
 */
class User

inline fun <reified T> typeOfOrNull(): KType? = try {
    typeOf<T>()
} catch (_: Throwable) {
    null
}

inline fun <reified T> plainType(): KType = typeOf<T>()

inline fun <reified T> nullableType(): KType = typeOf<T?>()

inline fun <reified T> nestedType(): KType = typeOf<List<T>>()

inline fun <reified A, reified B> pairType(): KType = typeOf<Map<A, B>>()

inline fun <reified T> info(): Pair<Class<*>, KType?> = T::class.java to typeOfOrNull<T>()

inline fun <reified T> everything(x: Any?): Triple<Boolean, Class<*>, KType> =
    Triple(x is T, T::class.java, typeOf<T>())

inline fun <reified T> checkAndClass(x: Any?): Pair<Boolean, Class<*>> = (x is T) to T::class.java

inline fun <reified T> castTo(x: Any?): Any? = x as T

inline fun <reified T> typeWithDefault(x: Any? = null): Pair<Any?, KType> = x to typeOf<T>()
