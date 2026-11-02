@file:OptIn(ExperimentalExtendedContracts::class, ExperimentalContracts::class)

package dev.kettle.util

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.ExperimentalExtendedContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * Performs the given [action] if `this` [Boolean] is `true`, then returns the original `Boolean` unchanged
 * -- a shorthand for `if (this) { action(); true } else { false }`, useful for acting on a
 * `Boolean`-returning operation's result while still propagating it:
 *
 * ```
 * tryStoreInDatabase().onTrue {
 *     return StorageStatus.SUCCESS
 * }
 * ```
 *
 * @see onFalse
 */
@IgnorableReturnValue
inline fun Boolean.onTrue(action: () -> Unit): Boolean {
    contract {
        callsInPlace(action, InvocationKind.AT_MOST_ONCE)
        this@onTrue holdsIn action
        returns(true) implies this@onTrue
        returns(false) implies !this@onTrue
    }
    if (this) action()
    return this
}

/**
 * Performs the given [action] if `this` [Boolean] is `false`, then returns the original `Boolean`
 * unchanged -- a shorthand for `if (this) { true } else { action(); false }`, useful for acting on a
 * `Boolean`-returning operation's result while still propagating it:
 *
 * ```
 * tryStoreInDatabase().onFalse {
 *     processError(queryDatabaseError())
 * }
 * ```
 *
 * @see onTrue
 */
@IgnorableReturnValue
inline fun Boolean.onFalse(action: () -> Unit): Boolean {
    contract {
        callsInPlace(action, InvocationKind.AT_MOST_ONCE)
        (!this@onFalse) holdsIn action
        returns(true) implies this@onFalse
        returns(false) implies !this@onFalse
    }
    if (!this) action()
    return this
}

/**
 * Performs the given [action] if `this` is `null`, then returns `this` unchanged -- a shorthand for
 * `if (this == null) { action(); null } else { this }`, useful for acting on a nullable result while
 * still propagating it:
 *
 * ```
 * val erased = tableStakesValueClassUnderlying(type).onNull {
 *     refuseAndAbortIfUnrepresentable(type, "enum class", fullName)
 * }
 * ```
 */
@IgnorableReturnValue
inline fun <T> T?.onNull(action: () -> Unit): T? {
    contract {
        callsInPlace(action, InvocationKind.AT_MOST_ONCE)
    }
    if (this == null) action()
    return this
}

/**
 * Checks [condition], and if it is `true`, runs the [block] and returns its result; returns `null`
 * otherwise -- a shorthand for `if (condition) { block() } else { null }`:
 *
 * ```
 * val popup: Popup? = ifOrNull(shouldSendPopup) { sendPopup() }
 * ```
 */
inline fun <T> ifOrNull(condition: Boolean, block: () -> T): T? {
    contract {
        callsInPlace(block, InvocationKind.AT_MOST_ONCE)
        condition holdsIn block
        returnsNotNull() implies condition
    }
    return if (condition) {
        block()
    } else {
        null
    }
}

/**
 * `this as? T`, as a postfix call -- avoids wrapping the cast in parentheses when chaining a safe call
 * right after it, e.g. `node.parent.asInstanceOf<IrClass>()?.typeParameters` instead of
 * `(node.parent as? IrClass)?.typeParameters`.
 */
inline fun <reified T> Any?.asInstanceOf(): T? = this as? T
