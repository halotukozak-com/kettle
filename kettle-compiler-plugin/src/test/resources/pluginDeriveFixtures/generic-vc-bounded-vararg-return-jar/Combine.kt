package kettle.sample

@JvmInline
value class Outcome<out V>(val raw: Any?) {
    val value: Any? get() = raw
}

fun <V, R : Outcome<V>> combine(vararg outcomes: R): Outcome<List<R>> = Outcome(outcomes.toList())

fun <V> gather(vararg values: V): Outcome<List<V>> = Outcome(values.toList())

fun <V, R : Outcome<V>> countAll(vararg outcomes: R): Int = outcomes.size

fun <N : Number> single(number: N): Outcome<N> = Outcome(number)
