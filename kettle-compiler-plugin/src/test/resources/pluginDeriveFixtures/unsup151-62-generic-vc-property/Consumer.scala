package kettle.consumer.g62prop

import kettle.sample.{Holder, top}

object Consumer {
  def run: String = {
    val h = new Holder()
    List(top.v, h.prop.v, h.nested.v.v).mkString("|")
  }
}
