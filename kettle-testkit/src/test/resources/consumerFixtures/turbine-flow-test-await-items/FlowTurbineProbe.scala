package kettle.consumer.turbine

import app.cash.turbine.{TurbineTestContext, test}
import halotukozak.kettle.runtime.*
import kotlinx.coroutines.flow.FlowKt
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.concurrent.duration.*

object FlowTurbineProbe:
  def run: String =
    given ExecutionContext = ExecutionContext.global
    val block = suspend[TurbineTestContext[Integer], Unit]: turbine =>
      val items = for
        first <- Future.fromSuspend[Integer](turbine.awaitItem())
        second <- Future.fromSuspend[Integer](turbine.awaitItem())
        _ <- Future.fromSuspend[Unit](turbine.awaitComplete())
      yield s"$first,$second"
      items.map(seen => result = seen).toSuspend
    Await.result(Future.fromSuspend[Unit](FlowKt.flowOf[Integer](1, 2).test(validate = block)), 30.seconds)
    result

  private var result = ""
