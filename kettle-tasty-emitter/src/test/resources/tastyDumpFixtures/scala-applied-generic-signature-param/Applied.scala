package kettle.ref

class Box[+A](val value: A)

class Applied:
  def unwrap(b: Box[String]): String = b.value
  def rewrap(b: Box[Int]): Box[Int] = b
  def nested(b: Box[Box[Int]]): Box[Int] = b.value
