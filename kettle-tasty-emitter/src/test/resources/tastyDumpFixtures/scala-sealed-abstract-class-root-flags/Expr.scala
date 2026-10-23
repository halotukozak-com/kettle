package kettle.ref

sealed abstract class Expr
case class Num(value: Int) extends Expr
case class Neg(inner: Expr) extends Expr
