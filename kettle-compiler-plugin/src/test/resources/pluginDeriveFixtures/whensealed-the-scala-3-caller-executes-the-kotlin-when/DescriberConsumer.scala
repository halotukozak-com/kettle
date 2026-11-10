package kettle.consumer.body
import kettle.sample.*

object DescriberConsumer {
  def run: String = {
    val d = new kettle.sample.Describer
    d.describe(Circle(1.5)) + "|" + d.describe(Square(2.0))
  }
}
