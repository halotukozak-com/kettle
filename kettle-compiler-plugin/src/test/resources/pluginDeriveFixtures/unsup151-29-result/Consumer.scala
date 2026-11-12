package kettle.consumer.vcmresult

import kettle.sample.Meters

object Consumer {
  def run: String = {
    val m = Meters(2.0)
    List(m.resLeft(4).toString, m.res(m.resLeft(4)).toString).mkString("|")
  }
}
