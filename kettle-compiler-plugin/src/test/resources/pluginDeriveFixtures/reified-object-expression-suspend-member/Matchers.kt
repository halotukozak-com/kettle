package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

interface Matcher<E : Any> {
    val eventClass: Class<E>

    suspend fun match(value: Any): Boolean
}

inline fun <reified E : Any> instanceMatcher(): Matcher<E> = object : Matcher<E> {
    override val eventClass: Class<E> = E::class.java

    override suspend fun match(value: Any): Boolean = value is E
}

fun matches(matcher: Matcher<*>, value: Any): Boolean {
    var outcome: Result<Boolean>? = null
    val block: suspend () -> Boolean = { matcher.match(value) }
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    return outcome?.getOrThrow() ?: error("the matcher suspended")
}

fun kotlinDirect(): String {
    val matcher = instanceMatcher<String>()
    return matcher.eventClass.simpleName + "," + matches(matcher, "x") + "," + matches(matcher, 1)
}
