package kettle.sample

inline fun <reified T : Any> javaName(): String = T::class.java.name

inline fun <reified T : Any> javaObjectName(): String = T::class.javaObjectType.name

fun directNames(): String = listOf(javaName<Int>(), javaObjectName<Int>(), javaName<String>()).joinToString(",")
