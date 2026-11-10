package kettle.sample

@JvmInline value class Inner(val v: Int)
@JvmInline value class Outer(val i: Inner)
@JvmInline value class Outer2(val o: Outer)

fun wrap(x: Outer): Outer = Outer(Inner(x.i.v + 1))
fun unwrap(o: Outer): Int = o.i.v
fun wrap2(x: Outer2): Outer2 = Outer2(Outer(Inner(x.o.i.v + 1)))
fun unwrap2(o: Outer2): Int = o.o.i.v
