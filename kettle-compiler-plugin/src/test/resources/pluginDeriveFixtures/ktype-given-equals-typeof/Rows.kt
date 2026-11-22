package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User

class Box<T>

class Pair2<A, B>

class Producer<out T>

class Consumer<in T>

class Bounded<T : Number>

class Recursive<T : Comparable<T>>

enum class Color { RED }

fun expected(): List<KType> = listOf(
    typeOf<Producer<User>>(),
    typeOf<Consumer<User>>(),
    typeOf<Pair2<User, String>>(),
    typeOf<Bounded<Int>>(),
    typeOf<Recursive<String>>(),
    typeOf<Color>(),
    typeOf<Pair<User, String>>(),
    typeOf<Producer<*>>(),
    typeOf<Box<in User>>(),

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
