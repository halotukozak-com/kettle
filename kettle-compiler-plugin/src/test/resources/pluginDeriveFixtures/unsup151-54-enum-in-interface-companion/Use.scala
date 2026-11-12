package kettle.consumer

import kettle.sample.Source

object Use {
  def run: String = Source.Kind.values.map(_.tag).mkString(",")
}
