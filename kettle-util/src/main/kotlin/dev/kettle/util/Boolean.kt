package dev.kettle.util

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * Similar to [takeIf] from the standard library, but lazy: [f] only runs when this is `true`.
 */
@OptIn(ExperimentalContracts::class)
inline fun <T> Boolean.ifTrue(f: () -> T): T? {
    contract {
        callsInPlace(f, InvocationKind.AT_MOST_ONCE)
    }
    return if (this) f() else null
}
