package kettle.sample

import kotlin.reflect.KProperty

class Accumulator {
    sealed class Value<out A> {
        abstract val value: A

        @Suppress("NOTHING_TO_INLINE")
        inline operator fun getValue(thisRef: Nothing?, property: KProperty<*>?): A = value
    }

    class Ok<out A>(override val value: A) : Value<A>()

    fun <A> track(held: A): Value<A> = Ok(held)
}

class Plain<A>(private val held: A) {
    operator fun getValue(thisRef: Nothing?, property: KProperty<*>?): A = held

    fun pick(other: A, marker: Nothing?): A = other
}
