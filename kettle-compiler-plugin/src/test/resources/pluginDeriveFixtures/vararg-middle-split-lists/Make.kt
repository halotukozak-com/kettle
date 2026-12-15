package kettle.sample

import kotlin.reflect.KClass

class Box<T>(val name: String?, val relaxed: Boolean, val interfaces: Int, val unitFun: Boolean, val value: String)

inline fun <reified T : Any> make(
    name: String? = null,
    relaxed: Boolean = false,
    vararg interfaces: KClass<*>,
    relaxUnitFun: Boolean = false,
    block: Box<T>.() -> Unit = {},
): Box<T> = Box<T>(name, relaxed, interfaces.size, relaxUnitFun, T::class.java.simpleName).apply(block)

fun plain(prefix: String, vararg parts: String, suffix: String = "!"): String = prefix + parts.joinToString("") + suffix
