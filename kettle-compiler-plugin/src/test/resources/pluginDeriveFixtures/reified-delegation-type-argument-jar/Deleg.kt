package kettle.sample

inline fun <reified U> typeNameOf(): String = kotlin.reflect.typeOf<U>().toString()

inline fun <reified T> listTypeName(): String = typeNameOf<List<T>>()

fun kotlinDirect(): String = listTypeName<String>()
