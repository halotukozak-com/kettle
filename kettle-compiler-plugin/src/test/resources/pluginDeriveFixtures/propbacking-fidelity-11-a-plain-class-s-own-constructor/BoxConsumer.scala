package kettle.consumer.props

import kettle.sample.Box

object BoxConsumer {
  def run: String = {
    val b = new Box[String]("hi")
    b.value
  }
}
