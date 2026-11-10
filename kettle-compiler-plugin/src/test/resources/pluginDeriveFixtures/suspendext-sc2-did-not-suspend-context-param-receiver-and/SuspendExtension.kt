package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

interface Logger { fun log(msg: String) }

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

suspend fun Int.doubledSuspend(): Int = this * 2

suspend fun String.greetSuspend(greeting: String): String = greeting + ", " + this

context(logger: Logger)
suspend fun String.shoutSuspend(): String {
    logger.log("shout " + this)
    return uppercase() + "!"
}

suspend fun Int.doubledLater(gate: Gate): Int = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resume(this * 2) }, "kettle-resumer").start()
}

suspend fun String.echoLater(gate: Gate, suffix: String): String = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resume(this + suffix + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
}
