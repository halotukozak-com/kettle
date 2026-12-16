package kettle.consumer.resultreceiverdefault

import kettle.sample.{ok, failed, plain, failureAs, combined, again}

object Consumer {
  def run: String = {
    var seen = ""
    val described = failureAs(failed("boom"))[IllegalStateException](e => seen = e.getMessage)
    val defaulted = failureAs(failed("late"))[IllegalStateException]()
    List(ok(5).plain(), ok(5).plain(1), failed("x").plain(), described, seen, defaulted,
      combined(ok(1)), combined(failed("y")), ok(4).again().plain(0)).mkString("|")
  }
}
