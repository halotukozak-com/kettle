package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class BoomException(message: String) : RuntimeException(message)

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

fun okResult(x: Int): Result<Int> = Result.success(x)

fun failResult(): Result<Int> = Result.failure(BoomException("boom"))

fun show(r: Result<Int>): String = r.fold({ "ok:$it" }, { "err:${it.message}" })

@JvmInline
value class Distance(val metres: Int) {
    suspend fun param(r: Result<Int>): String = r.fold({ "ok:${metres + it}" }, { "err:${it.message}" })

    suspend fun param(r: Result<Int>, extra: Int): String =
        r.fold({ "ok:${metres + it + extra}" }, { "err:${it.message}" })

    suspend fun ret(x: Int): Result<Int> =
        if (x >= 0) Result.success(metres + x) else Result.failure(BoomException("neg"))

    suspend fun both(r: Result<Int>): Result<Int> = r.map { it + metres }

    suspend fun withDefault(a: Int = 1, r: Result<Int>): String = "$a:" + show(r)

    suspend fun later(gate: Gate, r: Result<Int>): String = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume(r.fold({ "ok:${metres + it}" }, { "err:${it.message}" })) }, "kettle-resumer").start()
    }
}
