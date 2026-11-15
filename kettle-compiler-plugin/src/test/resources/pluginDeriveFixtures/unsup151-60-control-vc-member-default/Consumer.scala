package kettle.consumer.vcmemberdefault

import kettle.sample.Distance

object Consumer {
  def run: String = {
    val d = Distance(7)
    List(d.plain(1), d.plain(1, 9)).mkString("|")
  }
}
