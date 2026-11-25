package kettle.consumer.inlinelambdacatch

import kettle.sample.Either
import kettle.sample.catchOnly

object Consumer {
  def run: String = {
    val failed = new Either[Throwable, String](new IllegalStateException("boom"), null, false)
    val ok = new Either[Throwable, String](null, "fine", true)
    val matching = catchOnly[String, IllegalStateException, String](failed)((r, e) => r.note(e)).toString
    val passthrough = catchOnly[String, IllegalStateException, String](ok)((r, e) => r.note(e)).toString
    val mismatch =
      try catchOnly[String, java.io.IOException, String](failed)((r, e) => r.note(e)).toString
      catch { case e: IllegalStateException => "rethrown " + e.getMessage }
    List(matching, passthrough, mismatch).mkString(",")
  }
}
