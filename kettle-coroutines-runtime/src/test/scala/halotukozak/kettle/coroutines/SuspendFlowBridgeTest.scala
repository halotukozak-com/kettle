package halotukozak.kettle.coroutines

import halotukozak.kettle.runtime.*
import kotlin.coroutines.Continuation
import kotlinx.coroutines.flow.FlowKt.*
import kotlinx.coroutines.flow.{Flow, FlowCollector}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

// suspend[T,R]'s only real caller: bridges a Scala function into FlowKt.onEach's raw suspend action, against
// the whole-jar-derived kotlinx-coroutines-core-jvm.
class SuspendFlowBridgeTest:

  @Test
  def `suspend bridges a Scala function into FlowKt onEach's raw suspend action, with no caller-side cast`(): Unit = {
    val flow: Flow[Int] = flowOf(1, 2, 3)
    val seen = ListBuffer[Int]()
    val decorated: Flow[Int] = onEach(
      flow,
      suspend { v =>
        seen += v
        kotlin.Unit.INSTANCE
      },
    )

    val received = ListBuffer[Int]()
    val future = Future.fromSuspend[Unit]:
      decorated.collect(new FlowCollector[Int]:
        override def emit(value: Int)(using Continuation[Unit]): Unit | CoroutineSuspended = {
          received += value
          ()
        })
    Await.result(future, 5.seconds)
    assertEquals(List(1, 2, 3), seen.toList)
    assertEquals(List(1, 2, 3), received.toList)
  }
