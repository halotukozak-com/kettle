package kettle.sample

sealed class Expr
data class Num(val value: Int) : Expr()
data class Neg(val inner: Int) : Expr()
