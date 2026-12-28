package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

interface Source {
    fun pending(): Result<Int>?

    suspend fun fetch(): Result<Int> = Result.success(1)

    suspend fun load(): Result<Int>
}

private class KotlinSource(private val ready: Boolean) : Source {
    override fun pending(): Result<Int>? = if (ready) Result.success(2) else null

    override suspend fun load(): Result<Int> = Result.success(3)
}

fun kotlinSource(ready: Boolean): Source = KotlinSource(ready)

fun drain(source: Source): String {
    var out = "pending"
    suspend { "${source.fetch()},${source.load()}" }
        .startCoroutine(Continuation(EmptyCoroutineContext) { out = it.getOrThrow() })
    return "${source.pending()},$out"
}
