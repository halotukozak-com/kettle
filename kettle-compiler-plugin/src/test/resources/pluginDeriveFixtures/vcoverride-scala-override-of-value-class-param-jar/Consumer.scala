package kettle.consumer.vcoverride

import kettle.sample.*

final class ScalaHandler extends Handler:
  def handle(o: Ordinal): Int = o.v * 2

object Consumer:
  def run: String =
    val scala = new ScalaHandler
    val kotlin = kotlinHandler()
    List(
      scala.handle(Ordinal(5)),
      callHandler(scala, 4),
      kotlin.handle(Ordinal(5)),
      callHandler(kotlin, 4)
    ).mkString("|")
