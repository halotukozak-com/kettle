package halotukozak.kettle.util

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.coroutines.cancellation.CancellationException

@PublishedApi
internal class Break : CancellationException() {
    override fun fillInStackTrace(): Throwable? = null
}

public class BreakContext

@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
public fun assume(pred: Boolean) {
    contract { returns() implies (pred) }
    if (!pred) abort()
}

@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
public fun <T : Any> T?.nn(): T {
    contract { returns() implies (this@nn != null) }
    assume(this != null)
    return this
}

/** Prefix form of [nn], for a receiver expression too long or multi-line to dot into comfortably. */
@IgnorableReturnValue
@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
public fun <T : Any> assumeNotNull(e: T?): T {
    contract { returns() implies (e != null) }
    return e.nn()
}

context(_: BreakContext)
public fun abort(): Nothing = throw Break()

@OptIn(ExperimentalContracts::class)
public inline fun <T> nullable(op: context(BreakContext) () -> T): T? {
    contract { callsInPlace(op, InvocationKind.AT_MOST_ONCE) }
    return context(BreakContext()) {
        try {
            op()
        } catch (_: Break) {
            null
        }
    }
}

context(_: BreakContext)
internal fun <R, T : R> Result<T>.getOrAbort(): R = getOrElse { abort() }

@OptIn(ExperimentalContracts::class)
public inline fun breakable(op: context(BreakContext) () -> Unit) {
    contract { callsInPlace(op, InvocationKind.AT_MOST_ONCE) }
    context(BreakContext()) {
        try {
            op()
        } catch (_: Break) {
        }
    }
}

public inline fun <T, R : Any> Iterable<T>.mapNullable(transform: context(BreakContext) (T) -> R?): List<R> =
    mapNotNull {
        nullable { transform(it) }
    }

/** [nullable], but for a Boolean-producing [op] that should read as `false` rather than `null` on abort. */
@OptIn(ExperimentalContracts::class)
public inline fun holds(op: context(BreakContext) () -> Boolean): Boolean {
    contract { callsInPlace(op, InvocationKind.AT_MOST_ONCE) }
    return nullable(op) ?: false
}
