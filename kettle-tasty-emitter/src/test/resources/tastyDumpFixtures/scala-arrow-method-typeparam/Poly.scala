package kettle.ref

class Box[+A](val value: A)

class Poly {
  def identity[A](a: A): A = a
  def wrap[A](a: A): Box[A] = Box(a)
  def bounded[A <: CharSequence](a: A): A = a
}

extension [A](a: A) def boxed: Box[A] = Box(a)
