package dev.kettle.runtime.fixture

import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import kotlin.coroutines.suspendCoroutine

suspend fun syncSuccess(x: Int): Int = x + 1

suspend fun syncThrow(): Int = throw IllegalStateException("boom")

suspend fun asyncSuccess(
    x: Int,
    gate: CountDownLatch,
    resumer: AtomicReference<Thread>,
): Int = suspendCoroutine { cont ->
    Thread {
        gate.await()
        resumer.set(Thread.currentThread())
        cont.resumeWith(Result.success(x * 2))
    }.start()
}

suspend fun asyncFailure(gate: CountDownLatch, resumer: AtomicReference<Thread>,): Int = suspendCoroutine { cont ->
    Thread {
        gate.await()
        resumer.set(Thread.currentThread())
        cont.resumeWith(Result.failure(RuntimeException("async boom")))
    }.start()
}

suspend fun syncUnit() {}

suspend fun asyncUnit(gate: CountDownLatch, resumer: AtomicReference<Thread>,): Unit = suspendCoroutine { cont ->
    Thread {
        gate.await()
        resumer.set(Thread.currentThread())
        cont.resumeWith(Result.success(Unit))
    }.start()
}

// suspendCoroutine's SafeContinuation rejects a second resume itself; the unintercepted form hands the
// caller's own continuation over, so a misbehaving callee really does reach it twice.
suspend fun resumesTwice(done: CountDownLatch, escaped: AtomicReference<Throwable?>,): Int =
    suspendCoroutineUninterceptedOrReturn { cont ->
        Thread {
            try {
                cont.resumeWith(Result.success(1))
                cont.resumeWith(Result.failure(RuntimeException("second")))
            } catch (t: Throwable) {
                escaped.set(t)
            } finally {
                done.countDown()
            }
        }.start()
        COROUTINE_SUSPENDED
    }
