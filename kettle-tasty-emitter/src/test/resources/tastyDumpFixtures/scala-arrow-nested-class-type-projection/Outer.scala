package kettle.ref

sealed abstract class Outer[+A, +B] {
  case class Inner[+A](value: A) extends Outer[A, Nothing]
  case class Other[+B](value: B) extends Outer[Nothing, B]
}

class User {
  def take(o: Outer[String, Int]): Int = 0
  def takeInner(i: Outer[_, _]#Inner[String]): String = i.value
}
