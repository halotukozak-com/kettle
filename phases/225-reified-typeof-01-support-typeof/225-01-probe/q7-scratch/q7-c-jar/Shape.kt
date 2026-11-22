package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User

inline fun <reified T : Any> c(crossinline body: suspend () -> T): suspend () -> KType = { body(); typeOf<T>() }

fun ok(): Int = 1
