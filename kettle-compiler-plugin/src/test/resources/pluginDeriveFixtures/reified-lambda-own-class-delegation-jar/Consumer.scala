package kettle.consumer.lambdaownclass

import kettle.sample.eagercatch.{Raise, catchOnly, checkKept, checkLater, kotlinDirect}
import kotlin.jvm.functions.Function1

object Consumer {
  def run: String = {
    val boom: Function1[Raise[String], String] = _ => throw new IllegalStateException("boom")
    val fine: Function1[Raise[String], String] = _ => "fine"
    val matching = catchOnly[IllegalStateException, String, String](boom)((r, e) => r.note(e)).invoke(new Raise("caught"))
    val passthrough = catchOnly[IllegalStateException, String, String](fine)((r, e) => r.note(e)).invoke(new Raise("caught"))
    val mismatch =
      try catchOnly[java.io.IOException, String, String](boom)((r, e) => r.note(e)).invoke(new Raise("caught"))
      catch { case e: IllegalStateException => "rethrown " + e.getMessage }
    val checks = List(
      checkLater[String]("a").invoke(),
      checkLater[String](Integer.valueOf(1)).invoke(),
      checkKept[Integer](Integer.valueOf(1)).invoke(),
      checkKept[Integer]("a").invoke()
    )
    (List(matching, passthrough, mismatch) ++ checks.map(_.toString)).mkString(",") + "|" + kotlinDirect()
  }
}
