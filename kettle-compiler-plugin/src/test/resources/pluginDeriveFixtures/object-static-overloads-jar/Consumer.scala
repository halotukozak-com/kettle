package kettle.consumer.staticovl
import kettle.staticovl.{Registry, Host}

object Consumer:
  def run: String =
    val a = Registry.find[String]("a")
    val b = Registry.find[String]("b", "1")
    val c = Registry.find[String]("c", null, "p")
    s"$a|$b|$c|${Registry.label()}|${Registry.label("x")}|${Registry.label("y", 2)}|${Registry.pick(1)}|${Registry.pick(1, 2)}|${Registry.ok}|${Host.make(1)}|${Host.make(2, "z")}"
