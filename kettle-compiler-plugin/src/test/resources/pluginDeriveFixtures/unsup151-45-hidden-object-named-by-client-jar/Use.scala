package kettle.consumer

import kettle.sample.Shape

object Use {
  def label(s: Shape): String = s match {
    case Shape.HiddenObject => "hidden"
    case _ => "other"
  }
}
