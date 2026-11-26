package kettle.consumer.crossinlinecatch

import kettle.sample.{Raise, catchOnly, kotlinDirect}
import kotlin.jvm.functions.Function1

object Consumer {
  def run: String = {
    val boom: Function1[Raise[String], String] = _ => throw new IllegalStateException("boom")
    val fine: Function1[Raise[String], String] = _ => "fine"
    val matching = catchOnly[String, IllegalStateException, String](boom)((r, e) => r.note(e)).invoke(new Raise("caught"))
    val passthrough = catchOnly[String, IllegalStateException, String](fine)((r, e) => r.note(e)).invoke(new Raise("caught"))
    val mismatch =
      try catchOnly[String, java.io.IOException, String](boom)((r, e) => r.note(e)).invoke(new Raise("caught"))
      catch { case e: IllegalStateException => "rethrown " + e.getMessage }
    List(matching, passthrough, mismatch).mkString(",") + "|" + kotlinDirect()
  }
}
