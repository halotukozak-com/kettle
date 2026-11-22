package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User

class Box<T>

fun expected(): List<KType> = listOf(
    typeOf<User>(),
    typeOf<List<User>>(),
    typeOf<Map<String, List<Int>>>(),
    typeOf<Int>(),
    typeOf<String>(),
    typeOf<List<*>>(),
    typeOf<Box<out User>>(),
    typeOf<Box<User>>(),
    typeOf<Box<List<User>>>(),
    typeOf<Set<User>>(),
)
