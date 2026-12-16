package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

open class Base {
    protected open fun handle(o: Ordinal): String = "base" + o.v
}
