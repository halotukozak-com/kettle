package halotukozak.kettle.util

/**
 * Runs [body] on a fresh thread whose stack is [stackBytes] large, joins it, and rethrows whatever it threw
 * (including a [StackOverflowError]) on the calling thread. A depth test that must prove a function does not
 * recurse on the call stack runs inside this: on the default thread a few thousand frames are already enough
 * to overflow, so only a small, fixed stack makes the outcome independent of the machine.
 */
fun onSmallStack(stackBytes: Long, body: () -> Unit) {
    var thrown: Throwable? = null
    val thread = Thread(
        null,
        {
            try {
                body()
            } catch (t: Throwable) {
                thrown = t
            }
        },
        "on-small-stack",
        stackBytes,
    )
    thread.start()
    thread.join()
    val failure = thrown
    if (failure != null) {
        throw failure
    }
}
