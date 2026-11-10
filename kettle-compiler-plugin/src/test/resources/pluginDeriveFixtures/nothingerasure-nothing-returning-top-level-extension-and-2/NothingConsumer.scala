package kettle.consumer.nothing

import kettle.nothing.*

object NothingConsumer {
  def run: String = {
    val a = try { boom("top-level"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
    val b = try { new java.lang.StringBuilder("ext:").failInto("receiver"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
    val c = try { Halt.now("object"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
    a + "|" + b + "|" + c
  }
}
