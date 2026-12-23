package kettle.sample

class Expr<T>(val label: String)

interface OpBuilder {
    infix operator fun <T : Number?, S : T> Expr<T>.rem(t: S): String = "$label%$t"
}

object Ops : OpBuilder
