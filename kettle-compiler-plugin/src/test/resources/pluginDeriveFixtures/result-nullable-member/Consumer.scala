package kettle.consumer.resultnullable

import kettle.sample.{Handler, Quiet, Slot, kotlinSlot}
import kotlin.Result
import halotukozak.kettle.runtime.{Result as KResult}

final class ScalaSlot(value: Result[Int]) extends Slot {
  val pending: Result[Int] = value
}

object Consumer {
  def run: String = {
    val present = Handler(KResult.box(KResult.success(1)))
    val absent = Handler(null)
    List(
      present.empty,
      present.result,
      absent.empty,
      absent.result,
      Quiet(null).empty,
      Quiet(KResult.box(KResult.success(2))).empty,
      kotlinSlot(true).pending,
      kotlinSlot(false).pending,
      kotlinSlot(true).describe(),
      ScalaSlot(KResult.box(KResult.success(5))).describe(),
      ScalaSlot(null).describe()
    ).mkString("|")
  }
}
