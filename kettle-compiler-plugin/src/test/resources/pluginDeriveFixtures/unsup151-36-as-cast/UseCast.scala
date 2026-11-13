package kettle.consumer

import kettle.sample.castTo

object UseCast {
  def run: String = {
    val ok = castTo[String]("s", classOf[String])
    val failed = try { castTo[String](Integer.valueOf(1), classOf[String]); "no-throw" } catch { case _: ClassCastException => "cce" }
    ok + "-" + failed
  }
}
