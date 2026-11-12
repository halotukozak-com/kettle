package kettle.consumer

import kettle.sample.Widget

object Use {
  def run: String = Widget.Kind.values.map(_.tag).mkString(",")
}
