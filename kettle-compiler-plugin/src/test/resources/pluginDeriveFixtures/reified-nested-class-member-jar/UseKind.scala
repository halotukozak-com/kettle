package kettle.consumer

import kettle.sample.Outer

object UseKind {
  def run: String = Outer.Registry().kind[String]("x")
}
