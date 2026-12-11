package kettle.sample

@JvmInline
value class Box<T>(val v: T)

open class Base {
    open val b: Box<String> = Box("base")
}

open class Middle : Base() {
    override val b: Box<String> = Box("middle")
}

class Leaf : Middle() {
    override val b: Box<String> = Box("leaf")
}

fun read(base: Base): String = base.b.v
