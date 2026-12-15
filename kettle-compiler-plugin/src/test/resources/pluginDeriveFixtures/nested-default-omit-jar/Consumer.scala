package kettle.consumer.nesteddefault

import kettle.sample.Outer

object Consumer {
  def run(): String = {
    val n = new Outer.Nest[String]("u")
    n.show() + "|" + n.show(5)
  }
}
