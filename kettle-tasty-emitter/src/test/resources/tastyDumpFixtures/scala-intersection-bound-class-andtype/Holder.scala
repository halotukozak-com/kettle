package kettle.ref

trait A { def a: Int }
trait B { def b: Int }

class Holder[T <: A & B](val value: T):
  def sum: Int = value.a + value.b
