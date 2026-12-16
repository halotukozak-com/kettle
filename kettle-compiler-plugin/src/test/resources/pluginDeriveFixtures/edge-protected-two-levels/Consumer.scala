package kettle.consumer.protectedtwolevels

import kettle.sample.Base

abstract class Middle extends Base(5) {
  override protected def label(): String = "middle"
  protected def bump(): Int = {
    counter = counter + 1
    counter
  }
}

final class Leaf extends Middle {
  override protected def label(): String = "leaf>" + super.label()
  override protected def step(): Int = bump() + twice(seed)
}

object Consumer {
  def run: String = new Leaf().describe()
}
