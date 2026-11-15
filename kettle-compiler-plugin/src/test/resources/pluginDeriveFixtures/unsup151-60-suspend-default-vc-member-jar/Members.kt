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
value class Distance(val metres: Int) {
    suspend fun trailing(a: Int, b: Int = 5): String = "$metres:$a:$b"

    suspend fun mixed(other: Distance, k: Int = 3): String = "$metres+${other.metres}:$k"

    suspend fun leading(a: Int = 1, b: Int): String = "$metres:$a:$b"

    suspend fun later(gate: Gate, a: Int, b: Int = 5): String = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume("$metres:$a:$b") }, "kettle-resumer").start()
    }
}

@JvmInline
value class Tag(val text: String) {
    suspend fun repeat(n: Int = 2): String = text.repeat(n)
}
