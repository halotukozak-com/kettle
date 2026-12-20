package kettle.sample

@JvmInline value class Inner(val v: Int)
@JvmInline value class Outer(val i: Inner)

fun unwrap(o: Outer): Int = o.i.v
