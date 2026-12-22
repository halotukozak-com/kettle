package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

@JvmInline
value class Meters(val value: Double)

suspend fun scaled(m: Meters, by: Int = 2): String = (m.value * by).toString()

suspend fun scaledLater(m: Meters, gate: Gate, by: Int = 2): String = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resume((m.value * by).toString()) }, "kettle-resumer").start()
}

class Scaler(val k: Int) {
    suspend fun scale(m: Meters, by: Int = 2): String = (m.value * by * k).toString()
}
