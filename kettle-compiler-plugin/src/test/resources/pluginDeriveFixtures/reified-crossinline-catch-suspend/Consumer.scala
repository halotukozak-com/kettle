package kettle.consumer.crossinlinecatchsuspend

import kettle.sample.suspendcatch.{Raise, boomEffect, catchOnly, fineEffect, kotlinDirect}

object Consumer {
  def run: String = {
    val matching = catchOnly[String, IllegalStateException, String](boomEffect())((r, e, _) => r.note(e)).run(new Raise("caught"))
    val passthrough = catchOnly[String, IllegalStateException, String](fineEffect())((r, e, _) => r.note(e)).run(new Raise("caught"))
    val mismatch =
      try catchOnly[String, java.io.IOException, String](boomEffect())((r, e, _) => r.note(e)).run(new Raise("caught"))
      catch { case e: IllegalStateException => "rethrown " + e.getMessage }
    List(matching, passthrough, mismatch).mkString(",") + "|" + kotlinDirect()
  }
}
