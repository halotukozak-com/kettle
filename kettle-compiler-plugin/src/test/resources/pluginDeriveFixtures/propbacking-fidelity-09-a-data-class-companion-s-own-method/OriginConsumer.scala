package kettle.consumer.props

import kettle.sample.Point

object OriginConsumer {
  def run: String = {
    val p = Point.origin()
    s"${p.x},${p.y}"
  }
}
