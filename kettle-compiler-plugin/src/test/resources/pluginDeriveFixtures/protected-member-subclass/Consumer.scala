package kettle.consumer.protectedmember

import kettle.sample.{Base, KotlinBase}

final class ScalaBase extends Base(5) {
  override protected def label(): String = "scala"
  override protected def step(): Int = {
    counter = counter + 10
    twice(seed) + counter
  }
}

object Consumer {
  def run: String =
    List(new KotlinBase().describe(), new ScalaBase().describe()).mkString("|")
}
