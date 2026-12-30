package kettle.sample.flows

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

interface Sink<in T> {
    suspend fun emit(value: T)
}

interface Source<out T> {
    suspend fun collect(sink: Sink<T>)
}

inline fun <T> Source<T>.filterBy(crossinline predicate: suspend (T) -> Boolean): Source<T> {
    val upstream = this
    return object : Source<T> {
        override suspend fun collect(sink: Sink<T>) {
            upstream.collect(
                object : Sink<T> {
                    override suspend fun emit(value: T) {
                        if (predicate(value)) sink.emit(value)
                    }
                },
            )
        }
    }
}

inline fun <reified R> Source<*>.filterIsInstance(): Source<R> = (this as Source<Any?>).filterBy { it is R } as Source<R>

fun mixedSource(): Source<Any?> = object : Source<Any?> {
    override suspend fun collect(sink: Sink<Any?>) {
        for (value in listOf("a", 1, "b", 2.5)) sink.emit(value)
    }
}

fun collectAll(source: Source<Any?>): String {
    val seen = mutableListOf<Any?>()
    var outcome: Result<Unit>? = null
    val block: suspend () -> Unit = {
        source.collect(
            object : Sink<Any?> {
                override suspend fun emit(value: Any?) {
                    seen += value
                }
            },
        )
    }
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    outcome?.getOrThrow() ?: error("the source suspended")
    return seen.joinToString(",")
}

fun kotlinDirect(): String = collectAll(mixedSource().filterIsInstance<String>())
