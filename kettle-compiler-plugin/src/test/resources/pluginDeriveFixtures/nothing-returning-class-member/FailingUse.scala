package kettle.consumer

import kettle.sample.{Aborter, Failer}

object FailingUse:
  private def message(call: => Nothing): String =
    try call
    catch case e: IllegalStateException => e.getMessage

  def run: String =
    val failer = new Failer()
    val aborter: Aborter = failer
    List(message(failer.fail("a")), message(failer.abort("b")), message(aborter.abort("c"))).mkString("|")
