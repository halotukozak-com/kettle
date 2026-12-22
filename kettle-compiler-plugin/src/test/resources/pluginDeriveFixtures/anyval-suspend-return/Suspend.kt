package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@JvmInline
value class Meters(val value: Double)

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

suspend fun load(id: Int): Meters = Meters(id * 1.5)

suspend fun loadLater(gate: Gate, id: Int): Meters = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resume(Meters(id * 2.0)) }, "kettle-resumer").start()
}

suspend fun plainInt(): Int = 7

suspend fun plainString(): String = "s"

class Holder(val base: Double) {
    suspend fun scaled(k: Int): Meters = Meters(base * k)
}
