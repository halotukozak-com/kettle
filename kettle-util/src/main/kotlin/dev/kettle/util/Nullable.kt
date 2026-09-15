package dev.kettle.util

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.coroutines.cancellation.CancellationException

@PublishedApi
internal class Break : CancellationException() {
    override fun fillInStackTrace(): Throwable? = null
}

class BreakContext

@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
fun assume(pred: Boolean) {
    contract { returns() implies (pred) }
    if (!pred) abort()
}

@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
fun <T> assumeNotNull(e: T?): T {
    contract { returns() implies (e != null) }
    assume(e != null)
    return e
}

@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
fun <T> T?.nn(): T {
    contract { returns() implies (this@nn != null) }
    assume(this != null)
    return this
}

context(_: BreakContext)
fun abort(): Nothing = throw Break()

@OptIn(ExperimentalContracts::class)
inline fun <T> nullable(op: context(BreakContext) () -> T): T? {
    contract { callsInPlace(op, InvocationKind.AT_MOST_ONCE) }
    return context(BreakContext()) {
        try {
            op()
        } catch (_: Break) {
            null
        }
    }
}

@OptIn(ExperimentalContracts::class)
inline fun <T> catchNulls(op: () -> T): T? {
    contract { callsInPlace(op, InvocationKind.AT_MOST_ONCE) }
    return context(BreakContext()) {
        try {
            op()
        } catch (_: NullPointerException) {
            null
        }
    }
}

@OptIn(ExperimentalContracts::class)
inline fun breakable(op: context(BreakContext) () -> Unit) {
    contract { callsInPlace(op, InvocationKind.AT_MOST_ONCE) }
    context(BreakContext()) {
        try {
            op()
        } catch (_: Break) {
        }
    }
}
