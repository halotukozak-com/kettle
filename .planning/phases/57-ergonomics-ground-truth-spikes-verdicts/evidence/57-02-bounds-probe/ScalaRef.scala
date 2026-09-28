object ScalaRefAB { def pick[T <: A & B](t: T): T = t }
object ScalaRefBA { def pick[T <: B & A](t: T): T = t }
class ScalaRefClassAB[T <: A & B](val value: T)
