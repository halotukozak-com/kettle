package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

class Counter(val start: Int) {
    suspend fun answer(): Int = 42
    suspend fun plus(x: Int): Int = start + x
    suspend fun label(prefix: String): String = prefix + start
    suspend fun answerLater(gate: Gate): Int = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume(start * 2) }, "kettle-resumer").start()
    }
}

interface UserDao {
    suspend fun count(): Int
    suspend fun findName(id: Int): String
    suspend fun deleteAll()
}

class InMemoryUserDao : UserDao {
    override suspend fun count(): Int = 3
    override suspend fun findName(id: Int): String = "user" + id
    override suspend fun deleteAll() {}
}

class SlowUserDao(private val gate: Gate) : UserDao {
    override suspend fun count(): Int = 0
    override suspend fun findName(id: Int): String = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume("slow" + id + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
    }
    override suspend fun deleteAll() {}
}

interface Store<T> {
    suspend fun get(id: Int): T
}

class StringStore : Store<String> {
    override suspend fun get(id: Int): String = "item" + id
}

interface Greeting {
    suspend fun greet(name: String): String = "hello, " + name
    suspend fun greetLater(gate: Gate, name: String): String = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume("later, " + name + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
    }
    fun plainGreet(name: String): String = "plain, " + name
}

class DefaultGreeting : Greeting

class LoudGreeting : Greeting {
    override suspend fun greet(name: String): String = "HELLO, " + name.uppercase()
}

open class Repo {
    open suspend fun load(key: String): String = "base:" + key
    open suspend fun loadLater(gate: Gate, key: String): String = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume("base-later:" + key) }, "kettle-resumer").start()
    }
    open fun describe(): String = "base"
}

class CachedRepo : Repo() {
    override suspend fun load(key: String): String = "cached:" + key + "|" + super.load(key)
    override suspend fun loadLater(gate: Gate, key: String): String = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume("cached-later:" + key + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
    }
    override fun describe(): String = "cached"
}
