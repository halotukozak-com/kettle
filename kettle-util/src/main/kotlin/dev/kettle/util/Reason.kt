package dev.kettle.util

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.ExperimentalExtendedContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.coroutines.cancellation.CancellationException

@PublishedApi
internal class ReasonBreak(val text: String?) : CancellationException() {
    override fun fillInStackTrace(): Throwable? = null
}

class ReasonContext

/**
 * Like [assume], but for the "String? reason, or null when it's fine" shape used throughout this codebase:
 * aborts [reason]'s block with [diagnostic]'s result when [pred] is false, otherwise continues.
 */
@OptIn(ExperimentalContracts::class, ExperimentalExtendedContracts::class)
context(_: ReasonContext)
inline fun assume(pred: Boolean, diagnostic: () -> String) {
    contract {
        returns() implies (pred)
        callsInPlace(diagnostic, InvocationKind.AT_MOST_ONCE)
        (!pred) holdsIn diagnostic
    }
    if (!pred) throw ReasonBreak(diagnostic())
}

/** Like [assumeNotNull], but for [reason]'s block: [diagnostic]'s result becomes the returned reason when
 *  [this@nn] is null. */
@OptIn(ExperimentalContracts::class, ExperimentalExtendedContracts::class)
context(_: ReasonContext)
inline fun <T> T?.nn(diagnostic: () -> String): T {
    contract {
        returns() implies (this@nn != null)
        callsInPlace(diagnostic, InvocationKind.AT_MOST_ONCE)
        (this@nn == null) holdsIn diagnostic
    }
    assume(this != null, diagnostic)
    return this
}

/** Unconditionally aborts [reason]'s block with [diagnostic]'s result -- the direct spelling of
 *  `assume(false) { diagnostic }`, for a branch that is already known to be the failure case. */
@OptIn(ExperimentalContracts::class)
context(_: ReasonContext)
inline fun abort(diagnostic: () -> String): Nothing {
    contract { callsInPlace(diagnostic, InvocationKind.EXACTLY_ONCE) }
    throw ReasonBreak(diagnostic())
}

context(_: ReasonContext)
fun success(): Nothing = throw ReasonBreak(null)

/**
 * Runs [op], returning the first [assume] failure's diagnostic string, or null when every [assume] in [op]
 * passed.
 */
@OptIn(ExperimentalContracts::class)
inline fun reason(op: context(ReasonContext) () -> Unit): String? {
    contract { callsInPlace(op, InvocationKind.AT_MOST_ONCE) }
    return context(ReasonContext()) {
        try {
            op()
            null
        } catch (e: ReasonBreak) {
            e.text
        }
    }
}
