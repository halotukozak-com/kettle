package kettle.consumer.reifiedboundedextensionreceiver

import kettle.sample.{cmpTo, tag, tagFirst}

object Consumer {
  def run: String = List(
    "b".tag[String](1),
    "b".tag[Integer](2),
    "c".tagFirst[String](3),
    "c".tagFirst[Integer](4),
    "d".cmpTo("e")
  ).mkString("|")
}
