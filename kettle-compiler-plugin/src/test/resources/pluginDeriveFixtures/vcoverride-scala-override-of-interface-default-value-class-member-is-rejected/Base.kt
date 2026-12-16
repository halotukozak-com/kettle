package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

interface Greeter {
    fun greet(o: Ordinal): String = "default" + o.v
}
