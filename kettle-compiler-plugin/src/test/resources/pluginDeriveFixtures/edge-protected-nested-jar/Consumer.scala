package kettle.consumer.protectednested

import kettle.sample.Outer

final class ScalaInner extends Outer.Inner(5) {
  override protected def tag(): String = "scala"
  def run: Int = {
    counter = counter + 10
    twice(seed) + counter
  }
}

object Consumer {
  def run: String = {
    val scala = new ScalaInner()
    List(new Outer.Inner(3).describe(), scala.describe(), scala.run.toString).mkString("|")
  }
}
