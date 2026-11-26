package kettle.sample

@JvmInline
value class Nel<out E> internal constructor(val all: List<E>)

fun <E> nelOf(head: E, tail: List<E>): Nel<E> = Nel(listOf(head) + tail)

interface Accumulate<E> {
    fun accumulateAll(errors: Nel<E>): String
}

fun kotlinAccumulate(): Accumulate<String> = object : Accumulate<String> {
    override fun accumulateAll(errors: Nel<String>): String = "kotlin:" + errors.all.joinToString(",")
}

fun drive(accumulate: Accumulate<String>): String = accumulate.accumulateAll(nelOf("x", listOf("y")))
