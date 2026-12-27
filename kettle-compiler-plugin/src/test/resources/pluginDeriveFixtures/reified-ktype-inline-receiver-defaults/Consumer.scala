package kettle.consumer.ktypeinlinereceiver

import kettle.sample.{Scope, kotlinDirect, tag}

object Consumer {
  def run: String = {
    val fromScala = "a".tag[Int](1) + "|" + "b".tag[String]("x", "?") + "|" + new Scope("p").label[Long](2L) + "|" + new Scope("q").label[Int](3, 4)
    fromScala + "#" + kotlinDirect()
  }
}
