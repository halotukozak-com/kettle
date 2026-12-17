package kettle.capturedsuspend

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

abstract class Reference<T> {
    val type: Type = (javaClass.genericSuperclass as ParameterizedType).actualTypeArguments.single()
}

suspend fun load(label: String, reference: Reference<*>): String {
    suspendCoroutine { it.resume(Unit) }
    return "$label: ${reference.type.typeName}"
}

suspend fun loadBoth(
    label: String,
    first: Reference<*>,
    second: Reference<*>
): String {
    suspendCoroutine { it.resume(Unit) }
    return "$label: ${first.type.typeName}, ${second.type.typeName}"
}

suspend inline fun <reified A, reified B> describeBoth(label: String): String =
    loadBoth(label, object : Reference<A>() {}, object : Reference<B>() {})

suspend inline fun <reified T> describe(label: String): String = load(label, object : Reference<T>() {})

suspend inline fun <reified T> String.describeWith(suffix: String): String =
    load(this + suffix, object : Reference<T>() {})

class Prefix(val value: String)

context(prefix: Prefix)
suspend inline fun <reified T> describeIn(label: String): String =
    load(prefix.value + label, object : Reference<T>() {})
