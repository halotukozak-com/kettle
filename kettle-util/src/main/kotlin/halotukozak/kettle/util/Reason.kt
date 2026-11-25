package halotukozak.kettle.util

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.ExperimentalExtendedContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.coroutines.cancellation.CancellationException

@PublishedApi
internal class ReasonBreak(val text: String?) : CancellationException() {
    override fun fillInStackTrace(): Throwable? = null
}

public class ReasonContext

/**
 * Like [assume], but for the "String? reason, or null when it's fine" shape used throughout this codebase:
 * aborts [reason]'s block with [diagnostic]'s result when [pred] is false, otherwise continues.
 */
@OptIn(ExperimentalContracts::class, ExperimentalExtendedContracts::class)
context(_: ReasonContext)
public inline fun assume(pred: Boolean, diagnostic: () -> String) {
    contract {
        returns() implies (pred)
        callsInPlace(diagnostic, InvocationKind.AT_MOST_ONCE)
        (!pred) holdsIn diagnostic
    }
    if (!pred) throw ReasonBreak(diagnostic())
}

/** Unconditionally aborts [reason]'s block with [diagnostic]'s result -- the direct spelling of
 *  `assume(false) { diagnostic }`, for a branch that is already known to be the failure case. */
@OptIn(ExperimentalContracts::class)
context(_: ReasonContext)
public inline fun abort(diagnostic: () -> String): Nothing {
    contract { callsInPlace(diagnostic, InvocationKind.EXACTLY_ONCE) }
    throw ReasonBreak(diagnostic())
}

context(_: ReasonContext)
public fun success(): Nothing = throw ReasonBreak(null)

/**
 * Runs [op], returning the first [assume] failure's diagnostic string, or null when every [assume] in [op]
 * passed.
 */
@OptIn(ExperimentalContracts::class)
public inline fun reason(op: context(ReasonContext) () -> Unit): String? {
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
