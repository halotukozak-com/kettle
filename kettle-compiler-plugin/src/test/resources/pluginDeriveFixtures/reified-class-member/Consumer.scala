package kettle.consumer.reifiedclassmember

import kettle.sample.Registry

object Consumer {
  def run: String = {
    val registry = new Registry("entries=")
    val accepted = s"${registry.accepts[String]("x")},${registry.accepts[String](Integer.valueOf(1))}"
    registry.register[String]("x", "full", () => "a")
    registry.register[java.lang.Integer]("x", describe = () => "b")
    s"$accepted|${registry.report()}"
  }
}
