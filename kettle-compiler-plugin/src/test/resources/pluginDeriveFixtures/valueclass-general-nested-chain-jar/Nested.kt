package kettle.sample

@JvmInline value class Cents(val raw: Long)

@JvmInline value class Wrapped(val inner: Cents)

fun wrap(c: Cents): Wrapped = Wrapped(c)

fun unwrap(w: Wrapped): Cents = w.inner

fun total(w: Wrapped): Long = w.inner.raw

fun total(raw: Long): Long = -raw

fun Wrapped.doubled(): Wrapped = Wrapped(Cents(inner.raw * 2))

fun start(): Cents = Cents(21L)
