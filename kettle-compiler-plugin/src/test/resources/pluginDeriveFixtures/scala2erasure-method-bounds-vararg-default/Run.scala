package kettle.consumer

import kettle.sample.*

object Run {
  def run: String = List(new Selector().best(Array("x", "z", "y")), new Selector().withDefault("q"), topBest("m", "n")).mkString("|")
}
