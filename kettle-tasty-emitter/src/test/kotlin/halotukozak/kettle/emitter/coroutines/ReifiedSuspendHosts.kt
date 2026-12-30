package halotukozak.kettle.emitter.coroutines

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

object Parking {
    @JvmField
    var parked: Continuation<Int>? = null
}

suspend fun park(): Int = suspendCoroutine { Parking.parked = it }

suspend fun settle(n: Int): Int = park() + n

suspend inline fun <reified T> twoPoints(x: Any?, base: Long): String {
    val first = settle(1)
    val second = settle(first)
    return (x is T).toString() + ":" + base + ":" + first + ":" + second
}

suspend inline fun <reified T> tailOnly(x: Any?): Int {
    if (x is T) return settle(1)
    return settle(2)
}

suspend inline fun <reified T> classLiteral(x: Any?): String {
    val settled = settle(1)
    return T::class.java.simpleName + ":" + settled + ":" + x
}

suspend inline fun <reified T> nullableCheck(x: Any?): String {
    val settled = settle(1)
    return (x is T?).toString() + ":" + settled
}

fun resumeParked(value: Int) {
    val continuation = checkNotNull(Parking.parked) { "nothing is waiting" }
    Parking.parked = null
    continuation.resume(value)
}
