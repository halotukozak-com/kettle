package halotukozak.kettle.runtime.reflect.fixture

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User

class Box<T>

object Outer {
    class Inner
}

fun expectedUser(): KType = typeOf<User>()

fun expectedListOfUser(): KType = typeOf<List<User>>()

fun expectedMapStringListInt(): KType = typeOf<Map<String, List<Int>>>()

fun expectedInt(): KType = typeOf<Int>()

fun expectedLong(): KType = typeOf<Long>()

fun expectedBoolean(): KType = typeOf<Boolean>()

fun expectedString(): KType = typeOf<String>()

fun expectedAny(): KType = typeOf<Any>()

fun expectedStarList(): KType = typeOf<List<*>>()

fun expectedArrayOfString(): KType = typeOf<Array<String>>()

fun expectedInner(): KType = typeOf<Outer.Inner>()

fun expectedBoxOfUser(): KType = typeOf<Box<User>>()

fun expectedBoxOfListOfUser(): KType = typeOf<Box<List<User>>>()

fun expectedSetOfUser(): KType = typeOf<Set<User>>()

fun expectedMapStringUser(): KType = typeOf<Map<String, User>>()

fun expectedBoxOfOutUser(): KType = typeOf<Box<out User>>()

fun expectedNullableListOfNullableUser(): KType = typeOf<List<User?>?>()

fun expectedNullableInt(): KType = typeOf<Int?>()

fun expectedNullableString(): KType = typeOf<String?>()

fun expectedNullableListOfUser(): KType = typeOf<List<User>?>()

fun nullableRows(): Map<String, KType> = mapOf(
    "String" to typeOf<String?>(),
    "List<User>" to typeOf<List<User>?>(),
    "Int" to typeOf<Int?>(),
    "Array<String>" to typeOf<Array<String>?>(),
    "User" to typeOf<User?>(),
)
