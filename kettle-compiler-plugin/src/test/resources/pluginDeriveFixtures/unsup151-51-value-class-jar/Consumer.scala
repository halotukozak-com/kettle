package kettle.consumer.n51vc

import kettle.sample.{`add meters`, `make meters`, `double it`, Holder, Meters}

object Consumer {
  def run: String =
    List(
      `add meters`(Meters(2.0), 1).toString,
      `make meters`(5.0).v.toString,
      `double it`(Meters(4.0))().toString,
      new Holder().`scale it`(Meters(2.0)).toString
    ).mkString("|")
}
