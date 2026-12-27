package kettle.sample.routes

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.reflect.KType
import kotlin.reflect.typeOf

class Reply(val label: String, val kType: KType)

class Route(private val handler: suspend (String) -> Reply) {
    fun call(input: String): Reply {
        var outcome: Result<Reply>? = null
        handler.startCoroutine(input, Continuation(EmptyCoroutineContext) { outcome = it })
        return outcome!!.getOrThrow()
    }
}

inline fun <reified T : Any> routeOrRaise(prefix: String, status: Int): Route =
    Route { input -> Reply("$prefix:$status:${T::class.simpleName}:${input is T}", typeOf<T>()) }

fun expectedString(): Reply = routeOrRaise<String>("get", 200).call("body")

fun expectedInt(): Reply = routeOrRaise<Int>("put", 201).call("body")

fun expectedList(): Reply = routeOrRaise<List<String>>("post", 202).call("body")
