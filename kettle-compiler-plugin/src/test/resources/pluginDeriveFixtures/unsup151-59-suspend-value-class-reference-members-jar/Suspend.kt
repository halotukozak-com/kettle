package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@JvmInline
value class UserId(val raw: String)

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

class Registry(val prefix: String) {
    suspend fun userOf(raw: String): UserId = UserId(prefix + raw)

    suspend fun userOfLater(gate: Gate, raw: String): UserId = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume(UserId(prefix + raw + "?")) }, "kettle-resumer").start()
    }
}

object Directory {
    suspend fun userOf(raw: String): UserId = UserId("dir:" + raw)

    suspend fun userOfLater(gate: Gate, raw: String): UserId = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume(UserId("dir:" + raw + "?")) }, "kettle-resumer").start()
    }
}
