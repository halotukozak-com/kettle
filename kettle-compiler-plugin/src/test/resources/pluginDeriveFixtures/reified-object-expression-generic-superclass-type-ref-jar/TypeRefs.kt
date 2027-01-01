package kettle.sample

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

abstract class TypeReference<T> {
    val referencedType: Type = (javaClass.genericSuperclass as ParameterizedType).actualTypeArguments[0]
}

inline fun <reified T> typeRef(): Type = object : TypeReference<T>() {}.referencedType

inline fun <reified T> typeOfType(): Type = typeRef<T>()

fun directTypes(): String = listOf(typeRef<String>(), typeOfType<Int>()).joinToString(",") { it.typeName }
