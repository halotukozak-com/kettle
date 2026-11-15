package kettle.consumer.resultctxrecv
import kettle.sample.ctxreceiver.*

object ResultContextReceiver {
  def run: String = {
    given Tag = Tag("t")
    ok(9).tagged()
  }
}
