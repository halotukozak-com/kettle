package kettle.consumer
import kettle.dataenum.{Circle, Polygon, Shape, Square, Triangle}
object ShapeConsumer {
  def poly(p: Polygon): Int = p match {
    case Square(s) => s * 10
    case Triangle(b, h) => b * h
  }
  def area(s: Shape): Int = s match {
    case Circle(r) => r
    case p: Polygon => poly(p)
  }
  def run(): Int = area(Circle(1)) + area(Square(2)) + area(Triangle(3, 4))
}
