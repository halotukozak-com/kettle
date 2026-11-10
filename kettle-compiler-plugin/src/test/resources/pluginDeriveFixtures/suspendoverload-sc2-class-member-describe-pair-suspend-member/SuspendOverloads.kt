package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

fun load(id: Int): String = "sync:" + id
suspend fun load(id: Int, tag: String): String = "async:" + id + tag

fun tally(xs: List<String>): Int = xs.size
suspend fun tally(xs: List<Int>): Int = xs.sum()

fun fetch(id: Int): String = "sync-fetch:" + id
suspend fun fetch(id: Int, gate: Gate): String = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resume("async-fetch:" + id + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
}

class Svc(val base: Int) {
    fun get(): Int = base
    suspend fun get(x: Int): Int = base + x
    fun describe(): String = "plain:" + base
    suspend fun describe(gate: Gate): String = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume("suspended:" + base + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
    }
}

interface Api {
    fun ping(): String
    suspend fun ping(n: Int): String
}

class ApiImpl : Api {
    override fun ping(): String = "pong"
    override suspend fun ping(n: Int): String = "pong" + n
}
