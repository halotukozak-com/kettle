package kettle.sample.routing

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.typeOf

class TypeInfo(val type: KClass<*>, val reifiedType: KType?)

inline fun <reified T> typeInfo(): TypeInfo = TypeInfo(T::class, typeOf<T>())

class Call(private val raw: String) {
    suspend fun <T : Any> receive(info: TypeInfo): T = suspendCoroutine { continuation ->
        val value: Any = if (info.type == Int::class) raw.length else raw
        continuation.resume(info.type.javaObjectType.cast(value) as T)
    }
}

suspend inline fun <reified T : Any> Call.receive(): T = receive(typeInfo<T>())

class RoutingContext(val call: Call, val log: MutableList<String>)

typealias Handler = suspend RoutingContext.() -> Unit

class Route {
    private val handlers = mutableListOf<Pair<String, Handler>>()

    fun handle(path: String, body: Handler): Route = apply { handlers += path to body }

    fun dispatch(path: String, raw: String): List<String> {
        val log = mutableListOf<String>()
        for ((registered, handler) in handlers) {
            if (registered != path) continue
            handler.startCoroutine(RoutingContext(Call(raw), log), Continuation(EmptyCoroutineContext) { it.getOrThrow() })
        }
        return log
    }
}

fun Route.post(path: String, body: Handler): Route = handle(path, body)

inline fun <reified R : Any> Route.post(path: String, crossinline body: suspend RoutingContext.(R) -> Unit): Route =
    post(path) {
        body(call.receive())
    }

fun kotlinDirect(): String {
    val route = Route()
    route.post<String>("/s") { value -> log += "String:$value" }
    route.post<Int>("/i") { value -> log += "Int:${value + 1}" }
    return (route.dispatch("/s", "abc") + route.dispatch("/i", "abc")).joinToString(",")
}
