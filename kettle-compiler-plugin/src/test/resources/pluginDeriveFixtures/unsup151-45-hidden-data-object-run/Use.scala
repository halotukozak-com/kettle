package kettle.consumer

import kettle.sample.{Circle, Shape, Shapes}

object Use {
  def label(s: Shape): String = s match {
    case _: Circle => "circle"
    case _ => "other"
  }

  def run: String = label(Shapes.circle()) + "," + label(Shapes.hidden())
}
