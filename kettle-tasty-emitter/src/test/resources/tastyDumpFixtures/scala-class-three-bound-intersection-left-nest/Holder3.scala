package kettle.ref

trait A { def a: Int }
trait B { def b: Int }
trait C { def c: Int }

class Holder3[T <: A & B & C](val value: T):
  def sum: Int = value.a + value.b + value.c
