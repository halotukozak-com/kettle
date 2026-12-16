package kettle.consumer.reifiedextensionreceiver

import kettle.sample.{check, has, last, pick, viaSuspend}

object Consumer {
  def run: String = List(
    7.check[String]("a"),
    check(7)[Integer]("a"),
    "s".has[String](),
    "s".has[Number](),
    7.pick[String]("a", "b"),
    pick(0)[String]("a", "b"),
    7.last[String]("x", _ => "flat"),
    7.last[String]("y") { _ => "curried" },
    7.last("z") { _ => 1 },
    7.viaSuspend[String]("s", _ + "!"),
    viaSuspend(7)[String]("t", _ + "?")
  ).mkString("|")
}
