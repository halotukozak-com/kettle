package halotukozak.kettle.runtime.reflect.fixture

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class Pair2<A, B>

class Triple3<A, B, C>

class Producer<out T>

class Consumer<in T>

class Mixed<in A, out B>

interface Marker

class Bounded<T : Number>

class Recursive<T : Comparable<T>>

class Holder {
    class Nested
}

enum class Color { RED, GREEN }

object Singleton

private fun row(vararg entries: Pair<String, KType>): Map<String, KType> = mapOf(*entries)

fun primitiveRows(): Map<String, KType> = row(
    "Int" to typeOf<Int>(),
    "Long" to typeOf<Long>(),
    "Short" to typeOf<Short>(),
    "Byte" to typeOf<Byte>(),
    "Char" to typeOf<Char>(),
    "Boolean" to typeOf<Boolean>(),
    "Double" to typeOf<Double>(),
    "Float" to typeOf<Float>(),
    "String" to typeOf<String>(),
    "Any" to typeOf<Any>(),
    "kotlin.Unit" to typeOf<Unit>(),
)

fun arrayRows(): Map<String, KType> = row(
    "Array[Int]" to typeOf<IntArray>(),
    "Array[Long]" to typeOf<LongArray>(),
    "Array[Short]" to typeOf<ShortArray>(),
    "Array[Byte]" to typeOf<ByteArray>(),
    "Array[Char]" to typeOf<CharArray>(),
    "Array[Boolean]" to typeOf<BooleanArray>(),
    "Array[Double]" to typeOf<DoubleArray>(),
    "Array[Float]" to typeOf<FloatArray>(),
    "Array[String]" to typeOf<Array<String>>(),
    "Array[User]" to typeOf<Array<User>>(),
    "Array[Array[String]]" to typeOf<Array<Array<String>>>(),
    "Array[Array[Int]]" to typeOf<Array<IntArray>>(),
    "Array[List[User]]" to typeOf<Array<List<User>>>(),
    "Array[Array[Array[User]]]" to typeOf<Array<Array<Array<User>>>>(),
)

fun collectionRows(): Map<String, KType> = row(
    "List[User]" to typeOf<List<User>>(),
    "Set[User]" to typeOf<Set<User>>(),
    "Map[String, User]" to typeOf<Map<String, User>>(),
    "Collection[User]" to typeOf<Collection<User>>(),
    "Iterable[User]" to typeOf<Iterable<User>>(),
    "Iterator[User]" to typeOf<Iterator<User>>(),
    "List[List[List[Int]]]" to typeOf<List<List<List<Int>>>>(),
    "Map[String, Map[Int, List[User]]]" to typeOf<Map<String, Map<Int, List<User>>>>(),
    "Set[Set[User]]" to typeOf<Set<Set<User>>>(),
    "List[Array[String]]" to typeOf<List<Array<String>>>(),
    "List[Any]" to typeOf<List<Any>>(),
    "List[star]" to typeOf<List<*>>(),
    "Map[star, star]" to typeOf<Map<*, *>>(),
    "Map[String, star]" to typeOf<Map<String, *>>(),
)

fun userClassRows(): Map<String, KType> = row(
    "User" to typeOf<User>(),
    "Box[User]" to typeOf<Box<User>>(),
    "Pair2[User, String]" to typeOf<Pair2<User, String>>(),
    "Triple3[User, String, Int]" to typeOf<Triple3<User, String, Int>>(),
    "Box[Box[Box[User]]]" to typeOf<Box<Box<Box<User>>>>(),
    "Box[List[User]]" to typeOf<Box<List<User>>>(),
    "Box[List[Box[User]]]" to typeOf<Box<List<Box<User>>>>(),
    "Box[List[Pair2[String, User]]]" to typeOf<Box<List<Pair2<String, User>>>>(),
    "Bounded[Integer]" to typeOf<Bounded<Int>>(),
    "Recursive[String]" to typeOf<Recursive<String>>(),
    "Holder.Nested" to typeOf<Holder.Nested>(),
    "Outer.Inner" to typeOf<Outer.Inner>(),
    "Color" to typeOf<Color>(),
    "Singleton.type" to typeOf<Singleton>(),
    "Marker" to typeOf<Marker>(),
    "kotlin.Pair[User, String]" to typeOf<Pair<User, String>>(),
    "kotlin.Triple[User, String, Int]" to typeOf<Triple<User, String, Int>>(),
)

fun varianceRows(): Map<String, KType> = row(
    "Producer[User]" to typeOf<Producer<User>>(),
    "Consumer[User]" to typeOf<Consumer<User>>(),
    "Mixed[User, String]" to typeOf<Mixed<User, String>>(),
    "Producer[star]" to typeOf<Producer<*>>(),
    "Consumer[star]" to typeOf<Consumer<*>>(),
    "Box[out User]" to typeOf<Box<out User>>(),
    "Box[in User]" to typeOf<Box<in User>>(),
    "Box[star]" to typeOf<Box<*>>(),
    "Box[out Box[in User]]" to typeOf<Box<out Box<in User>>>(),
    "Pair2[out User, in String]" to typeOf<Pair2<out User, in String>>(),
    "Pair2[star, out List[User]]" to typeOf<Pair2<*, out List<User>>>(),
    "Producer[out Box[star]]" to typeOf<Producer<Box<*>>>(),
)

fun functionRows(): Map<String, KType> = row(
    "Function0[Int]" to typeOf<() -> Int>(),
    "Function1[Int, String]" to typeOf<(Int) -> String>(),
    "Function2[Int, Int, Int]" to typeOf<(Int, Int) -> Int>(),
    "Function3[Int, Int, Int, Int]" to typeOf<(Int, Int, Int) -> Int>(),
    "Function0[Unit]" to typeOf<() -> Unit>(),
    "Function1[List[User], Box[User]]" to typeOf<(List<User>) -> Box<User>>(),
    "Function1[Function1[Int, Int], Int]" to typeOf<((Int) -> Int) -> Int>(),
    "Function1[String, Int] receiver" to typeOf<String.() -> Int>(),
)
