package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

open class Base {
    open fun handle(o: Ordinal): String = "base" + o.v

    open fun next(): Ordinal = Ordinal(1)

    fun run(v: Int): String = handle(Ordinal(v)) + "," + next().v
}

open class KotlinMiddle : Base() {
    override fun handle(o: Ordinal): String = "middle(" + super.handle(o) + ")"
}

class KotlinLeaf : KotlinMiddle() {
    override fun handle(o: Ordinal): String = "leaf(" + super.handle(o) + ")"

    override fun next(): Ordinal = Ordinal(super.next().v + 10)
}

interface Greeter {
    fun greet(o: Ordinal): String = "default" + o.v

    fun pick(): Ordinal = Ordinal(2)
}

interface LoudGreeter : Greeter {
    override fun greet(o: Ordinal): String = "loud(" + super.greet(o) + ")"
}

fun drive(g: Greeter): String = g.greet(Ordinal(3)) + "," + g.pick().v

class KotlinGreeter : Greeter

class KotlinLoudGreeter : LoudGreeter

class KotlinSuperGreeter : Greeter {
    override fun greet(o: Ordinal): String = "kgreet(" + super.greet(o) + ")"
}
