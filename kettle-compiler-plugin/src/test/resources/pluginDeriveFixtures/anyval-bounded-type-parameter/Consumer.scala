package kettle.consumer.bound

import kettle.sample.{Meters, Tools, KPicker, keep, meters, plain}

object Consumer {
  def run: String = List(plain(keep(meters(2.0))), plain(Tools().pick(meters(1.0), meters(3.0))), plain(KPicker().first(meters(5.0), meters(6.0)))).mkString("|")
}
