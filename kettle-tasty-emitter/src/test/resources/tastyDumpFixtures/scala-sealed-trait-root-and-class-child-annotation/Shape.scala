package kettle.ref

sealed trait Shape
case class Circle(radius: Double) extends Shape
case class Square(side: Double) extends Shape
