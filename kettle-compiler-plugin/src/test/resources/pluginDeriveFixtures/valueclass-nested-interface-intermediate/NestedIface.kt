package kettle.sample

@JvmInline value class Inner(val v: Int) : Comparable<Inner> {
    override fun compareTo(other: Inner): Int = v - other.v
}
@JvmInline value class Outer(val i: Inner)

fun wrapIface(x: Outer): Int = x.i.v
fun sanityIface(x: Int): Int = x
