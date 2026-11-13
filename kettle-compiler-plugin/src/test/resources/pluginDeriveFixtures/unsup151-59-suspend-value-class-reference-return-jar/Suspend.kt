package kettle.sample

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@JvmInline
value class UserId(val raw: String)

@JvmInline
value class MaybeRaw(val raw: String?)

@JvmInline
value class AccountId(val user: UserId)

class Gate {
    private val latch = CountDownLatch(1)
    fun open() { latch.countDown() }
    fun awaitOpen() { latch.await() }
}

suspend fun userOf(raw: String): UserId = UserId(raw + "!")

suspend fun userOfLater(gate: Gate, raw: String): UserId = suspendCoroutine { cont ->
    Thread({ gate.awaitOpen(); cont.resume(UserId(raw + "?")) }, "kettle-resumer").start()
}

suspend fun maybeUser(raw: String): UserId? = if (raw.isEmpty()) null else UserId(raw)

suspend fun maybeRaw(raw: String?): MaybeRaw = MaybeRaw(raw)

suspend fun maybeMaybeRaw(raw: String?, absent: Boolean): MaybeRaw? = if (absent) null else MaybeRaw(raw)

suspend fun accountOf(raw: String): AccountId = AccountId(UserId(raw))
