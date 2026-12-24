package kettle.consumer

import kettle.sample.{Failer, abort}

object FailingUse:
  private def message(call: => Nothing): String =
    try call
    catch case e: IllegalStateException => e.getMessage

  def run: String =
    val failer = new Failer()
    List(message(failer.fail()), message(failer.fail("x")), message(abort()), message(abort("y"))).mkString("|")
