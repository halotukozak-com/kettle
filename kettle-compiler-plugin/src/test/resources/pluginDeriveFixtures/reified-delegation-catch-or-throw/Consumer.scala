package kettle.consumer.reifieddelegationcatch

import kettle.sample.Outcome

object Consumer {
  def run: String = {
    val done = Outcome.catchOrThrow[IllegalStateException, String](() => "fine").toString
    val failed =
      Outcome.catchOrThrow[IllegalStateException, String](() => throw new IllegalStateException("boom")).toString
    val rethrown =
      try Outcome.catchOrThrow[java.io.IOException, String](() => throw new IllegalStateException("other")).toString
      catch { case e: IllegalStateException => "rethrown " + e.getMessage }
    List(done, failed, rethrown).mkString(",")
  }
}
