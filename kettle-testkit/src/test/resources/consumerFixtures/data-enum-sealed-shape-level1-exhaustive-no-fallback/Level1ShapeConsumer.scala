package kettle.consumer
import kettle.dataenum.{Circle, Polygon, Shape, Square}
object Level1ShapeConsumer {
  def poly(p: Polygon): Int = 0
  def area(s: Shape): Int = s match {
    case Circle(r) => r
    case p: Polygon => poly(p)
  }
  def run(): Int = area(Circle(5)) + area(Square(9))
}
