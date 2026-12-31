package halotukozak.kettle.emitter.coroutines

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.typeOf

object Parking {
    @JvmField
    var parked: Continuation<Int>? = null

    @JvmField
    var recorded: Int = 0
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

suspend inline fun <reified T> castTo(x: Any?): String {
    val settled = settle(1)
    val cast = x as T
    return "$cast:$settled"
}

suspend inline fun <reified T : Comparable<T>> castToBounded(x: Any?): String {
    val settled = settle(1)
    val cast = x as T
    return cast.compareTo(cast).toString() + ":" + settled
}

suspend inline fun <reified T> safeCastTo(x: Any?): String {
    val settled = settle(1)
    val cast = x as? T
    return "$cast:$settled"
}

suspend inline fun <reified T> nulls(n: Int): String {
    val settled = settle(1)
    val array = arrayOfNulls<T>(n)
    return array.javaClass.simpleName + ":" + array.size + ":" + settled
}

inline fun <reified A : Any> simpleNameOf(): String = A::class.java.simpleName

suspend inline fun <reified T> arrayLiteral(): String {
    val settled = settle(1)
    return simpleNameOf<Array<T>>() + ":" + settled
}

suspend inline fun <reified T> typeName(): String {
    val settled = settle(1)
    return typeOf<T>().toString() + ":" + settled
}

suspend inline fun <reified T> nullableTypeName(): String {
    val settled = settle(1)
    return typeOf<T?>().toString() + ":" + settled
}

suspend inline fun <reified T> nullIsT(): String {
    val settled = settle(1)
    return (null is T).toString() + ":" + settled
}

suspend inline fun <reified U> innerIs(x: Any?): String {
    val settled = settle(1)
    return (x is U).toString() + ":" + settled
}

suspend inline fun <reified T> callsInner(x: Any?): String {
    val inner = innerIs<T>(x)
    val settled = settle(2)
    return "$inner:$settled:" + (x as? T)
}

suspend inline fun <reified T> inLambda(x: Any?, y: Any?): String {
    val settled = settle(1)
    return listOf(x, y).map { it is T }.toString() + ":" + settled
}

suspend inline fun <reified T : Enum<T>> enumNames(): String {
    val settled = settle(1)
    return enumValues<T>().size.toString() + ":" + settled
}

suspend inline fun <reified T> anonymous(x: Any?): String {
    val settled = settle(1)
    val probe = object {
        fun test() = x is T
    }
    return probe.test().toString() + ":" + settled
}

suspend inline fun <reified T> nestedAnonymous(x: Any?): String {
    val settled = settle(1)
    val probe = object {
        fun test() = x is T
    }
    val nested = arrayOf(arrayOf(probe))
    return nested.size.toString() + nested[0].size + nested[0][0].test() + ":" + settled
}

object Greeter {
    @JvmField
    val greeting: String = String(charArrayOf('h', 'i'))

    suspend inline fun <reified T> greet(x: Any?): String {
        val settled = settle(1)
        return greeting + ":" + (x is T) + ":" + settled
    }

    suspend inline fun <reified T> greetTail(x: Any?): String = if (x is T) tell(greeting) else tell("no")
}

suspend fun tell(text: String): String = text + park()

suspend inline fun <reified T : Enum<T>> enumByName(name: String): String {
    val settled = settle(1)
    return enumValueOf<T>(name).toString() + ":" + settled
}

suspend fun record(n: Int) {
    Parking.recorded = park() + n
}

suspend inline fun <reified T> letsValue(
    x: Any?,
    n: Int,
    crossinline block: suspend (Int) -> Int
): String {
    val result = n.let { block(it) }
    return (x is T).toString() + ":" + result
}

suspend inline fun <reified T> withDefault(x: Any?, n: Int = 5): String {
    val settled = settle(n)
    return (x is T).toString() + ":" + settled
}

suspend inline fun <reified T> callsValue(
    x: Any?,
    n: Int,
    noinline block: suspend (Int) -> Int
): String {
    val first = block(n)
    val second = block(first)
    return (x is T).toString() + ":" + first + ":" + second
}

suspend inline fun <reified T> dropsResult(x: Any?, n: Int): String {
    record(n)
    return (x is T).toString() + ":" + n + ":" + Parking.recorded
}

suspend inline fun <reified T> dropsValueResult(
    x: Any?,
    n: Int,
    noinline block: suspend (Int) -> Unit
): String {
    block(n)
    return (x is T).toString() + ":" + n + ":" + Parking.recorded
}

fun resumeParked(value: Int) {
    val continuation = checkNotNull(Parking.parked) { "nothing is waiting" }
    Parking.parked = null
    continuation.resume(value)
}
