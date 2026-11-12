package kettle.consumer

import kettle.sample.Outer

object UseFlip {
  def run: String = new Outer().flip(Outer.Mode.A).toString
}
