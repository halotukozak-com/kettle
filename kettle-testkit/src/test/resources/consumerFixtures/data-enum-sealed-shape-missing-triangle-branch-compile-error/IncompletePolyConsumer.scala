package kettle.consumer
import kettle.dataenum.{Polygon, Square}
object IncompletePolyConsumer {
  def poly(p: Polygon): Int = p match {
    case Square(s) => s * 10
  }
  def run(): Int = poly(Square(1))
}
