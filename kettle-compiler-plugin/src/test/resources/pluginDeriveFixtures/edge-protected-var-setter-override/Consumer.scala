package kettle.consumer.protectedvar

import kettle.sample.{Base, KotlinBase}

final class ScalaBase extends Base {
  override protected var level: Int = 100
}

object Consumer {
  def run: String = List(new KotlinBase().bump(), new ScalaBase().bump()).mkString("|")
}
