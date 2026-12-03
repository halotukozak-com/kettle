package kettle.sample

import kotlin.reflect.typeOf

suspend fun settle(): Int = 1

suspend inline fun <reified T> typeName(): String {
    val settled = settle()
    return typeOf<T>().toString() + settled
}

fun greet(name: String): String = "hello " + name
