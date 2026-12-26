package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

@JvmInline
value class Box<T>(val v: T)

suspend fun produce(s: String): Box<String> = Box("top:$s")

class Producer {
    suspend fun produce(s: String): Box<String> = Box("member:$s")
}

interface Source<E> {
    suspend fun next(): Box<E>
}

fun stringSource(): Source<String> = object : Source<String> {
    override suspend fun next(): Box<String> = Box("source")
}

fun drain(source: Source<String>): String {
    var out = "pending"
    suspend { source.next().v }.startCoroutine(Continuation(EmptyCoroutineContext) { out = it.getOrThrow() })
    return out
}
