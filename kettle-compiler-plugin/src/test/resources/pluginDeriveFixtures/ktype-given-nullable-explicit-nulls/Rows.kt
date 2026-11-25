package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User

class Box<T>

class Pair2<A, B>

class Producer<out T>

fun expected(): List<KType> = listOf(
    typeOf<Long?>(),
    typeOf<Short?>(),
    typeOf<Byte?>(),
    typeOf<Char?>(),
    typeOf<Boolean?>(),
    typeOf<Double?>(),
    typeOf<Float?>(),
    typeOf<Any?>(),
    typeOf<User?>(),
    typeOf<IntArray?>(),
    typeOf<Array<String?>>(),
    typeOf<Array<String>?>(),
    typeOf<Array<Array<User?>?>?>(),
    typeOf<Set<User?>?>(),
    typeOf<Map<String?, List<User?>?>?>(),
    typeOf<Map<String, Map<Int?, List<User>?>>>(),
    typeOf<Collection<User?>>(),
    typeOf<Iterable<User>?>(),
    typeOf<Box<User?>>(),
    typeOf<Box<Box<User?>?>?>(),
    typeOf<Pair2<User?, String?>>(),
    typeOf<Pair2<User, String>?>(),
    typeOf<Producer<User?>?>(),
    typeOf<Box<out User?>>(),
    typeOf<Box<in User?>?>(),
    typeOf<List<*>?>(),
    typeOf<Box<*>?>(),
    typeOf<() -> Int?>(),
    typeOf<((User?) -> String)?>(),
    typeOf<Pair<User?, String>?>(),
    typeOf<List<User?>?>(),
    typeOf<Int?>(),
    typeOf<String?>(),
    typeOf<List<User>?>(),
)
