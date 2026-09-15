package dev.kettle.util

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.ExperimentalExtendedContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

@OptIn(ExperimentalContracts::class, ExperimentalExtendedContracts::class)
inline fun <T> takeIf(pred: Boolean, op: () -> T): T? {
    contract {
        callsInPlace(op, InvocationKind.AT_MOST_ONCE)
        pred holdsIn op
    }
    return if (pred) op() else null
}
