package kettle.sample

import kotlin.reflect.KType

inline fun <reified T> isA(value: Any?): Boolean = value is T

fun describe(type: KType): String = "${type.arguments.size} type argument, nullable=${type.isMarkedNullable}"
