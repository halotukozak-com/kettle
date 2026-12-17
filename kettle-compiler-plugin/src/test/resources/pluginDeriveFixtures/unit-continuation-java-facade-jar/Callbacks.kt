package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

fun resumeLater(c: Continuation<Unit>) {
    c.resume(Unit)
}
