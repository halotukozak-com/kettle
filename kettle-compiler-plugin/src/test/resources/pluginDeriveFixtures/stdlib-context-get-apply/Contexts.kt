package kettle.sample

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

class Tag(val name: String) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<Tag>

    override fun toString(): String = name
}

fun tag(): CoroutineContext.Element = Tag("tagged")
fun empty(): EmptyCoroutineContext = EmptyCoroutineContext
