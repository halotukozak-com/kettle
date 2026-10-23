package kettle.ref

trait A { def a: Int }
trait B { def b: Int }

object Bounds:
  def pick[T <: A & B](x: T): Int = x.a + x.b
