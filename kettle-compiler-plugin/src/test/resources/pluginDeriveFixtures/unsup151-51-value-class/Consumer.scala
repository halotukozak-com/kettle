package kettle.consumer.n51vc

import kettle.sample.{`add meters`, `make meters`, `double it`, Holder}

object Consumer {
  def run: String =
    List(
      `add meters`(2.0, 1).toString,
      `make meters`(5.0).toString,
      `double it`(4.0)().toString,
      new Holder().`scale it`(2.0).toString
    ).mkString("|")
}
