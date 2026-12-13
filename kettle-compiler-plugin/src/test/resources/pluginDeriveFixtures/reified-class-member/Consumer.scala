package kettle.consumer.reifiedclassmember

import kettle.sample.{Holder, Registry, Tagged}

object Consumer {
  def run: String = {
    val registry = new Registry("entries=")
    val accepted = s"${registry.accepts[String]("x")},${registry.accepts[String](Integer.valueOf(1))}"
    registry.register[String]("x", "full", () => "a")
    registry.register[java.lang.Integer]("x", describe = () => "b")
    val held = new Holder[String]("a").itemIs[String]("b")
    val tagged = new Tagged("t").describe[String](2)
    s"$accepted|${registry.report()}|$held|$tagged"
  }
}
