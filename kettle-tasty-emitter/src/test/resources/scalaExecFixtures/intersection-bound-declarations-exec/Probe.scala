package kettle.ref

trait A { def a: Int }
trait B { def b: Int }

final class AB(val a: Int, val b: Int) extends A, B, java.io.Serializable

object Bounds:
  def pick[T <: A & B](x: T): Int = x.a + x.b

class Holder[T <: A & B](val value: T):
  def sum: Int = value.a + value.b

object BoundsProbe:
  def run: Int =
    val ab = AB(3, 4)
    Bounds.pick(ab) + Holder(ab).sum
