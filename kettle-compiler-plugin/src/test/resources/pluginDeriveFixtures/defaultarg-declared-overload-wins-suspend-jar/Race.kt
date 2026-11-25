package kettle.sample

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

suspend fun <A, B> race(fa: () -> A, fb: () -> B): String = "declared:" + fa() + "/" + fb()

suspend fun <A, B> race(
    ctx: CoroutineContext = EmptyCoroutineContext,
    fa: () -> A,
    fb: () -> B,
): String = "full:" + (ctx === EmptyCoroutineContext) + ":" + fa() + "/" + fb()
