package kettle.consumer

import kettle.sample.Shape

object Use {
  def label(s: Shape): String = s match {
    case _: Shape.Hidden => "hidden"
    case _ => "other"
  }
}
