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

fun <T> sourceOf(vararg values: T): Source<T> = object : Source<T> {
    override suspend fun collect(sink: Sink<T>) {
        for (value in values) sink.emit(value)
    }
}

suspend fun <T : Any, R> combineLatest(
    sink: Sink<R>,
    sources: Array<Source<T>>,
    arrayFactory: () -> Array<T?>,
    transform: suspend Sink<R>.(Array<T>) -> Unit,
) {
    val latest = arrayFactory()
    for ((index, source) in sources.withIndex()) {
        source.collect(
            object : Sink<T> {
                override suspend fun emit(value: T) {
                    latest[index] = value
                }
            },
        )
    }
    sink.transform(latest.requireNoNulls())
}

fun <T> sourceBuilder(block: suspend Sink<T>.() -> Unit): Source<T> = object : Source<T> {
    override suspend fun collect(sink: Sink<T>) {
        sink.block()
    }
}

inline fun <reified T : Any, R> combineTransformAll(
    sources: List<Source<T>>,
    crossinline transform: suspend Sink<R>.(Array<T>) -> Unit,
): Source<R> {
    val sourceArray = sources.toTypedArray()
    return sourceBuilder {
        combineLatest(this, sourceArray, { arrayOfNulls<T>(sourceArray.size) }, { transform(it) })
    }
}

fun <T> collectAll(source: Source<T>): String {
    val seen = mutableListOf<T>()
    var outcome: Result<Unit>? = null
    val block: suspend () -> Unit = {
        source.collect(
            object : Sink<T> {
                override suspend fun emit(value: T) {
                    seen += value
                }
            },
        )
    }
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    outcome?.getOrThrow() ?: error("the source suspended")
    return seen.joinToString(",")
}

fun joiner(): suspend Sink<String>.(Array<String>) -> Unit = { values -> emit(values.joinToString("+")) }

fun letters(): List<Source<String>> = listOf(sourceOf("a"), sourceOf("b"))

fun kotlinDirect(): String =
    collectAll(combineTransformAll(letters()) { values: Array<String> -> emit(values.joinToString("+")) })
