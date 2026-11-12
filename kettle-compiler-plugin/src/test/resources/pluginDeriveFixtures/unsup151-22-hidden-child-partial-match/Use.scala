package kettle.consumer

import kettle.sample.{Circle, Shape}

object Use {
  def label(s: Shape): String = s match {
    case _: Circle => "circle"
  }
}
