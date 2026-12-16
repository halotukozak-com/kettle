package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

open class Base {
    open fun handle(o: Ordinal): String = "base" + o.v

    open fun next(): Ordinal = Ordinal(1)

    fun run(v: Int): String = handle(Ordinal(v)) + "," + next().v
}

interface Greeter {
    fun greet(o: Ordinal): String = "default" + o.v

    fun pick(): Ordinal = Ordinal(2)
}

fun drive(g: Greeter): String = g.greet(Ordinal(3)) + "," + g.pick().v

class KotlinGreeter : Greeter
