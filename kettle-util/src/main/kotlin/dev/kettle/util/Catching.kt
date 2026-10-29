package dev.kettle.util

import java.util.concurrent.CancellationException
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * Runs [block], returning its result, or `null` if it throws -- a shorthand for
 * `runCatching(block).getOrNull()`.
 */
@OptIn(ExperimentalContracts::class)
inline fun <T> catchToNull(block: () -> T): T? {
    contract { callsInPlace(block, InvocationKind.AT_MOST_ONCE) }
    return try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }
}

/**
 * Runs [block], returning its result, or [abort]s (within an enclosing [nullable]/[breakable]) if it
 * throws.
 */
@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
inline fun <T> runCatchingOrAbort(block: () -> T): T {
    contract { callsInPlace(block, InvocationKind.AT_MOST_ONCE) }
    return try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        abort()
    }
}

/** [runCatchingOrAbort], but also [abort]s if [block] returns `null` instead of just propagating it. */
@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
inline fun <T> runCatchingNotNullOrAbort(block: () -> T?): T {
    contract { callsInPlace(block, InvocationKind.AT_MOST_ONCE) }
    return assumeNotNull(runCatchingOrAbort(block))
}
