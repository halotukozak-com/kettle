package kettle.consumer

import kettle.sample.G

object Use {
  def run: String = new G.Mid.Leaf(2).f().toString + "|" + G.Mid.Kind.values.map(_.toString).mkString(",")
}
