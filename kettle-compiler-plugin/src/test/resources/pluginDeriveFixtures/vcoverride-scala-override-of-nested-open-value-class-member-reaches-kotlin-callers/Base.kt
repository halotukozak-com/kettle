package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

object Holder {
    open class Inner {
        open fun handle(o: Ordinal): String = "base" + o.v

        fun run(v: Int): String = handle(Ordinal(v))
    }
}

class Outer {
    interface Greeter {
        fun greet(o: Ordinal): String = "default" + o.v
    }

    fun drive(g: Greeter): String = g.greet(Ordinal(3))
}
