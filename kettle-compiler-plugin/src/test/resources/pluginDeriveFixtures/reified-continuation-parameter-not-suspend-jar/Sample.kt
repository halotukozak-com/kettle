package kettle.sample.continuationparam

import kotlin.coroutines.Continuation

inline fun <reified T : Any> matches(c: Continuation<Unit>?, x: Any?): Boolean = x is T
