package kettle.sample

@JvmInline value class Inner(val v: Int) : Comparable<Inner> {
    override fun compareTo(other: Inner): Int = v - other.v
}
@JvmInline value class Outer(val i: Inner)

fun outerOrNull(x: Int): Outer? = Outer(Inner(x))
fun describe(o: Outer?): String = o.toString()
fun countOuters(xs: List<Outer>): Int = xs.size
