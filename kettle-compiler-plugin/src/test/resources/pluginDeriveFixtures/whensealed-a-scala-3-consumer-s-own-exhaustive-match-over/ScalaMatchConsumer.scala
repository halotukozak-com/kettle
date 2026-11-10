package kettle.consumer.body
import kettle.sample.*

object ScalaMatchConsumer {
  def label(s: Shape): String = s match {
    case c: Circle => "circle:" + c.radius
    case q: Square => "square:" + q.side
  }

  def run: String = label(Circle(1.5)) + "|" + label(Square(2.0))
}
