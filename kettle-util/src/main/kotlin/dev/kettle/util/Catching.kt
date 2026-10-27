package dev.kettle.util

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * Runs [block], returning its result, or `null` if it throws -- a shorthand for
 * `runCatching(block).getOrNull()`.
 */
@OptIn(ExperimentalContracts::class)
inline fun <T> runCatchingOrNull(block: () -> T): T? {
    contract { callsInPlace(block, InvocationKind.AT_MOST_ONCE) }
    return try {
        block()
    } catch (e: Throwable) {
        null
    }
}
