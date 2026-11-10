package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

class BoomException(message: String) : RuntimeException(message)

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

// Synchronous (did-not-suspend) fast path -- no suspension point at all.
suspend fun resultOkSync(x: Int): Result<Int> = Result.success(x + 1)
suspend fun resultFailSync(x: Int): Result<Int> = Result.failure(BoomException("sync failure"))
suspend fun resultCrashSync(): Result<Int> = throw BoomException("sync crash")

// Genuine suspend-then-resume on a background thread -- forces the real async resumeWith path.
suspend fun resultOk(x: Int, gate: Gate): Result<Int> = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resume(Result.success(x + 1)) }, "kettle-resumer").start()
}

suspend fun resultFail(gate: Gate): Result<Int> = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resume(Result.failure(BoomException("async failure"))) }, "kettle-resumer").start()
}

// resumeWithException (not resume(Result.failure(...))) -- the genuine CPS-level crash signal,
// distinct from a legitimate Result.failure body value.
suspend fun resultCrash(gate: Gate): Result<Int> = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resumeWithException(BoomException("async crash")) }, "kettle-resumer").start()
}
