package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User(val name: String)

inline fun <reified T> nullableOf(): KType = typeOf<T?>()

inline fun <reified T> listOfType(): KType = typeOf<List<T>>()

inline fun <reified A, reified B> mapOfTypes(): KType = typeOf<Map<A, B>>()

fun expectedNullableUser(): KType = typeOf<User?>()

fun expectedNullableList(): KType = typeOf<List<User>?>()

fun expectedListOfNullableUser(): KType = typeOf<List<User?>>()

fun expectedStringIntMap(): KType = typeOf<Map<String, Int>>()
