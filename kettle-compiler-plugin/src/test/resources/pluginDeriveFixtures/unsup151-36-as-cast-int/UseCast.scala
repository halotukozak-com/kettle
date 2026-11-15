package kettle.consumer

import kettle.sample.castTo

object UseCast {
  def run: String = {
    val ok = castTo[Int](Integer.valueOf(3)).toString
    val failed = try { castTo[Int](java.lang.Long.valueOf(1L)); "no-throw" } catch { case _: ClassCastException => "cce" }
    ok + "-" + failed
  }
}
