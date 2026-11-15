// The fixtures are suspend functions that never suspend on purpose, and they block a thread on a latch to control
// when a coroutine resumes, so both IDE inspections would fire on code that is the point of the test.
@file:Suppress("RedundantSuspendModifier", "BlockingMethodInNonBlockingContext")

package halotukozak.kettle.runtime.fixture

import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import kotlin.coroutines.suspendCoroutine

suspend fun syncSuccess(x: Int): Int = x + 1

suspend fun syncThrow(): Int = throw IllegalStateException("boom")

// Declared-Result-return crash fixtures: pure kettle-runtime-level confirmation that a genuine coroutine
// crash still fails the Future even when the function's own declared return type is kotlin.Result -- never
// routed through Kettle's mapper/emitter, exactly like every other fixture in this file.
suspend fun resultCrashSync(): Result<Int> = throw IllegalStateException("sync result crash")

suspend fun resultCrashAsync(gate: CountDownLatch, resumer: AtomicReference<Thread>): Result<Int> =
    suspendCoroutine { cont ->
        Thread {
            gate.await()
            resumer.set(Thread.currentThread())
            cont.resumeWith(Result.failure(RuntimeException("async result crash")))
        }.start()
    }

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

suspend fun asyncFailure(gate: CountDownLatch, resumer: AtomicReference<Thread>): Int = suspendCoroutine { cont ->
    Thread {
        gate.await()
        resumer.set(Thread.currentThread())
        cont.resumeWith(Result.failure(RuntimeException("async boom")))
    }.start()
}

suspend fun syncUnit() {}

suspend fun asyncUnit(gate: CountDownLatch, resumer: AtomicReference<Thread>): Unit = suspendCoroutine { cont ->
    Thread {
        gate.await()
        resumer.set(Thread.currentThread())
        cont.resumeWith(Result.success(Unit))
    }.start()
}

// suspendCoroutine's SafeContinuation rejects a second resume itself; the unintercepted form hands the
// caller's own continuation over, so a misbehaving callee really does reach it twice.
suspend fun resumesTwice(done: CountDownLatch, escaped: AtomicReference<Throwable?>): Int =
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

// Real two/three-value-parameter suspend-functional-interface call sites: kotlinc compiles `action`'s
// declared type to a real Function3/Function4, the exact shape halotukozak.kettle.runtime.suspend2/suspend3 build
// from plain Scala -- matching e.g. FlowKt.scan's accumulator (Function3) or a 3-flow Flow.combine's
// transform (Function4).
suspend fun callSuspend2(
    a: Int,
    b: Int,
    action: suspend (Int, Int) -> Int,
): Int = action(a, b)

suspend fun callSuspend3(
    a: Int,
    b: Int,
    c: Int,
    action: suspend (Int, Int, Int) -> Int,
): Int = action(a, b, c)
