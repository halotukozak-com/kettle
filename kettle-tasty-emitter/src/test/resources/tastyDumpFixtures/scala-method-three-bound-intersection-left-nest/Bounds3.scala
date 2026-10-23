package kettle.ref

trait A { def a: Int }
trait B { def b: Int }
trait C { def c: Int }

object Bounds3:
  def pick[T <: A & B & C](x: T): Int = x.a + x.b + x.c
