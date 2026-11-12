package kettle.sample

sealed class Expr
class Num(val value: Int) : Expr()
internal class Cached<T>(val boxed: T) : Expr()

object Exprs {
    fun num(): Expr = Num(3)
    fun cached(): Expr = Cached("x")
}
