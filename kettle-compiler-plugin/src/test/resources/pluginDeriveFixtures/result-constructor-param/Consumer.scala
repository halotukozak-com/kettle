package kettle.consumer.resultctor

import kettle.sample.{Outcome, sealedOutcome}
import kotlin.Result
import halotukozak.kettle.runtime.{Result as KResult}

object Consumer {
  def run: String = {
    val ok = Outcome("ok", KResult.box(KResult.success(1)))
    val failed = Outcome("failed", KResult.box(KResult.failure[Int](new IllegalStateException("boom"))))
    val internal = sealedOutcome()
    List(ok.describe(), failed.describe(), ok.result, internal.label, internal.result).mkString("|")
  }
}
