package halotukozak.kettle.util

import java.util.concurrent.CancellationException
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * Runs [block], returning its result, or `null` if it throws -- a shorthand for
 * `runCatching(block).getOrNull()`.
 */
@OptIn(ExperimentalContracts::class)
public inline fun <T> catchToNull(block: () -> T): T? {
    contract { callsInPlace(block, InvocationKind.AT_MOST_ONCE) }
    return try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }
}
