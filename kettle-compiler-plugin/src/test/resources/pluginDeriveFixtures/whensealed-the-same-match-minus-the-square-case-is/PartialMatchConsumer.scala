package kettle.consumer.body
import kettle.sample.*

object PartialMatchConsumer {
  def label(s: Shape): String = s match {
    case c: Circle => "circle:" + c.radius
  }
}
